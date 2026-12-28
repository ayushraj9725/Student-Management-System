package com.student.management.students.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.DuplicateResourceException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.CustomFieldRequest;
import com.student.management.students.dto.response.FieldResponse.Definition;
import com.student.management.students.entity.CustomField;
import com.student.management.students.mapper.FieldMapper;
import com.student.management.students.repository.CustomFieldRepository;
import com.student.management.students.service.CustomFieldService;
import com.student.management.students.util.StudentWriteLog;
import com.student.management.students.validation.CustomFieldRules;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.IntStream;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomFieldServiceImpl implements CustomFieldService {
    private static final int MAX_ACTIVE_FIELDS = 20;
    private final CustomFieldRepository fields;
    private final FieldMapper mapper;
    private final EntityManager em;

    @Override
    public PageResponse<Definition> list(String slug, int page, int size) {
        var caller = CallerContext.require(slug, false);
        var result = fields.list(caller.organizationId(), CallerContext.page(page, size));
        log.debug("operation=custom_fields_read outcome=success organizationId={} userId={} results={}",
                caller.organizationId(), caller.userId(), result.getNumberOfElements());
        return PageResponse.of(result, mapper::definition);
    }

    @Override
    @Transactional
    public Definition create(String slug, CustomFieldRequest input) {
        var caller = CallerContext.require(slug, true);
        if (input.version() != null || input.retired()) {
            throw new BadRequestException("Create an active field without a version.");
        }
        CustomFieldRules.validate(input);
        if (fields.forUpdate(caller.organizationId(), input.code()).isPresent()) {
            throw new DuplicateResourceException("This field code is already in use.");
        }
        var field = mapper.newField(caller.organizationId(), freeSlot(caller.organizationId()));
        return save(caller, field, input);
    }

    /** The tenant/slot unique index resolves concurrent claims, including the first and last slot. */
    private int freeSlot(Long organizationId) {
        var used = fields.occupiedSlots(organizationId);
        return IntStream.rangeClosed(1, MAX_ACTIVE_FIELDS).filter(slot -> !used.contains(slot)).findFirst()
                .orElseThrow(() -> new DuplicateResourceException("A school can have at most 20 active custom fields."));
    }

    @Override
    @Transactional
    public Definition update(String slug, String code, CustomFieldRequest input) {
        var caller = CallerContext.require(slug, true);
        var field = fields.forUpdate(caller.organizationId(), code)
                .orElseThrow(() -> new ResourceNotFoundException("Custom field not found."));
        if (input.version() == null) throw new BadRequestException("Field version is required.");
        if (input.version() != field.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(CustomField.class, field.getId());
        }
        if (field.isRetired() || !code.equals(input.code()) || !field.getDataType().equals(input.dataType())) {
            throw new BadRequestException("Retired fields, field codes and data types cannot be changed.");
        }
        CustomFieldRules.validate(input);
        protectExistingAnswers(field, input);
        if (input.retired()) field.setActiveSlot(null);
        return save(caller, field, input);
    }

    private void protectExistingAnswers(CustomField field, CustomFieldRequest input) {
        boolean hasNewSection = !field.getSection().equals(input.section());
        boolean hasNewPrivacy = field.isSensitive() != CustomFieldRules.isSensitive(input);
        boolean hasRemovedOptions = field.getOptions() != null && input.options() != null
                && !input.options().containsAll(CustomFieldRules.choices(field.getOptions()));
        if ((hasNewSection || hasNewPrivacy || hasRemovedOptions) && fields.inUse(field.getOrganizationId(), field.getId())) {
            throw new BadRequestException("Retire a used field instead of moving it, changing privacy or removing choices.");
        }
    }

    private Definition save(Caller caller, CustomField field, CustomFieldRequest input) {
        mapper.configure(field, input);
        if (field.getId() == null) fields.save(field);
        em.flush();
        StudentWriteLog.afterCommit(() -> log.info("operation=custom_field_save outcome=success organizationId={} userId={} fieldId={} retired={}",
                caller.organizationId(), caller.userId(), field.getId(), field.isRetired()));
        return mapper.definition(field);
    }
}
