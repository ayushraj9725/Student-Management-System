package com.student.management.students.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.DuplicateResourceException;
import com.student.management.exception.ForbiddenException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.LookupRequest;
import com.student.management.students.dto.response.FieldResponse.Choice;
import com.student.management.students.entity.LookupValue;
import com.student.management.students.mapper.FieldMapper;
import com.student.management.students.repository.LookupValueRepository;
import com.student.management.students.service.LookupService;
import com.student.management.students.util.StudentWriteLog;
import com.student.management.students.validation.ProfileFields.Change;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LookupServiceImpl implements LookupService {
    private static final Map<String, String> LISTS = Map.of(
            "nationalityCode", "NATIONALITY", "motherTongueCode", "MOTHER_TONGUE",
            "boardOrUniversity", "BOARD", "mediumOfInstruction", "MEDIUM", "qualification", "QUALIFICATION");
    private final LookupValueRepository choices;
    private final FieldMapper mapper;
    private final PermissionChecker permissions;
    private final EntityManager em;

    private void requireList(String listCode) {
        if (!LISTS.containsValue(listCode)) throw new ResourceNotFoundException("List not found.");
    }

    @Override
    public PageResponse<Choice> list(String slug, String listCode, boolean includeInactive, int page, int size) {
        var caller = CallerContext.require(slug, false);
        requireList(listCode);
        if (includeInactive && !permissions.has("student:manage")) {
            throw new ForbiddenException("Inactive choices require settings access.");
        }
        var result = choices.choices(caller.organizationId(), listCode, includeInactive, CallerContext.page(page, size));
        log.debug("operation=student_lookups_read outcome=success organizationId={} userId={} results={}",
                caller.organizationId(), caller.userId(), result.getNumberOfElements());
        return PageResponse.of(result, mapper::choice);
    }

    @Override
    @Transactional
    public Choice create(String slug, String listCode, LookupRequest input) {
        var caller = CallerContext.require(slug, true);
        requireList(listCode);
        if (input.version() != null) throw new BadRequestException("Do not supply a version on creation.");
        if (!choices.matching(caller.organizationId(), Set.of(listCode), Set.of(input.code())).isEmpty()) {
            throw new DuplicateResourceException("This choice code already exists.");
        }
        return save(caller, mapper.newChoice(caller.organizationId(), listCode), input);
    }

    @Override
    @Transactional
    public Choice update(String slug, String listCode, String code, LookupRequest input) {
        var caller = CallerContext.require(slug, true);
        requireList(listCode);
        var choice = choices.owned(caller.organizationId(), listCode, code)
                .orElseThrow(() -> new ResourceNotFoundException("School choice not found."));
        if (!code.equals(input.code()) || input.version() == null) {
            throw new BadRequestException("Supply the original choice code and version.");
        }
        if (input.version() != choice.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(LookupValue.class, choice.getId());
        }
        return save(caller, choice, input);
    }

    private Choice save(Caller caller, LookupValue choice, LookupRequest input) {
        mapper.configure(choice, input);
        if (choice.getId() == null) choices.save(choice);
        em.flush();
        StudentWriteLog.afterCommit(() -> log.info("operation=student_lookup_save outcome=success organizationId={} userId={} choiceId={}",
                caller.organizationId(), caller.userId(), choice.getId()));
        return mapper.choice(choice);
    }

    /** Validate changed codes together; old or deactivated values do not block unrelated edits. */
    @Override
    public void validateChanges(Long organizationId, List<Change> changes) {
        var lists = new HashSet<String>();
        var codes = new HashSet<String>();
        var pending = new HashSet<Map.Entry<String, String>>();
        for (var change : changes) {
            String key = change.fieldCode();
            String list = LISTS.get(key.substring(key.lastIndexOf('.') + 1));
            if (list == null || change.after() == null) continue;
            String code = change.after();
            lists.add(list);
            codes.add(code);
            pending.add(Map.entry(list, code));
        }
        if (pending.isEmpty()) return;
        for (var choice : choices.matching(organizationId, lists, codes)) {
            if (choice.isActive()) pending.remove(Map.entry(choice.getListCode(), choice.getCode()));
        }
        if (!pending.isEmpty()) throw new BadRequestException("Select an active choice from the school list.");
    }
}
