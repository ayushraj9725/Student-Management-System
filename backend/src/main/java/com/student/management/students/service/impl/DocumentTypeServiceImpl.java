package com.student.management.students.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.DuplicateResourceException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.platform.api.OrganizationCreated;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.dto.request.DocumentRequest;
import com.student.management.students.dto.response.DocumentResponse.Policy;
import com.student.management.students.dto.response.DocumentResponse.Type;
import com.student.management.students.entity.DocumentPolicy;
import com.student.management.students.entity.StudentDocumentType;
import com.student.management.students.mapper.DocumentMapper;
import com.student.management.students.repository.DocumentPolicyRepository;
import com.student.management.students.repository.StudentDocumentFileRepository;
import com.student.management.students.repository.StudentDocumentTypeRepository;
import com.student.management.students.service.DocumentTypeService;
import com.student.management.students.util.StudentWriteLog;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentTypeServiceImpl implements DocumentTypeService {
    private final StudentDocumentTypeRepository types;
    private final DocumentPolicyRepository policies;
    private final StudentDocumentFileRepository files;
    private final DocumentMapper mapper;
    private final EntityManager em;

    @Override
    @EventListener
    @Transactional
    public void provision(OrganizationCreated event) {
        Long org = event.organizationId();
        if (policies.find(org).isPresent()) return;
        policies.save(mapper.newPolicy(org));
        if (!types.list(org).isEmpty()) return;
        seed(org, 1, "Photo", "M", false, null);
        seed(org, 2, "Birth certificate", "M", false, null);
        seed(org, 3, "Transfer certificate", "C", false, "PREVIOUS_SCHOOL");
        seed(org, 4, "Previous marksheet", "O", false, null);
        seed(org, 5, "Address proof", "O", false, null);
        seed(org, 6, "Parent ID proof", "O", true, null);
        seed(org, 7, "Category certificate", "C", false, "CATEGORY_BENEFIT");
    }

    private void seed(Long org, int order, String name, String rule, boolean sensitive, String condition) {
        var type = new StudentDocumentType();
        type.setOrganizationId(org);
        type.setStudentPhoto(order == 1);
        mapper.configure(type, new DocumentRequest.Type(name, rule, condition, null, sensitive, true, order, null));
        types.save(type);
    }

    @Override
    public List<Type> list(String slug) {
        return types.list(CallerContext.require(slug, false).organizationId()).stream().map(mapper::type).toList();
    }

    @Override
    @Transactional
    public Type create(String slug, DocumentRequest.Type input) {
        var caller = CallerContext.require(slug, true);
        if (input.version() != null) throw new BadRequestException("Do not supply a version when creating a document type.");
        policies.lock(caller.organizationId());
        var type = new StudentDocumentType();
        type.setOrganizationId(caller.organizationId());
        return save(caller, type, input);
    }

    @Override
    @Transactional
    public Type update(String slug, Long id, DocumentRequest.Type input) {
        var caller = CallerContext.require(slug, true);
        policies.lock(caller.organizationId());
        var type = types.forUpdate(caller.organizationId(), id).orElseThrow(() -> new ResourceNotFoundException("Document type not found."));
        if (input.version() == null) throw new BadRequestException("Document type version is required.");
        if (type.getVersion() != input.version()) throw new ObjectOptimisticLockingFailureException(StudentDocumentType.class, id);
        if (type.isSensitive() && !input.sensitive() && types.inUse(caller.organizationId(), id)) {
            throw new BadRequestException("Existing sensitive documents cannot be made public. Create a new document type instead.");
        }
        return save(caller, type, input);
    }

    private Type save(Caller caller, StudentDocumentType type, DocumentRequest.Type input) {
        if ("C".equals(input.requirement()) != (input.conditionCode() != null)
                || input.conditionNote() != null && (input.conditionCode() == null || input.conditionNote().indexOf(0) >= 0)) {
            throw new BadRequestException("Specify a condition only for conditional documents.");
        }
        if (types.duplicate(caller.organizationId(), input.name().strip(), type.getId() == null ? 0L : type.getId())) {
            throw new DuplicateResourceException("A document type with this name already exists.");
        }
        mapper.configure(type, input);
        if (type.getId() == null) types.save(type);
        em.flush();
        StudentWriteLog.afterCommit(() -> log.info("operation=document_type_save organizationId={} userId={} typeId={}",
                caller.organizationId(), caller.userId(), type.getId()));
        return mapper.type(type);
    }

    @Override
    public Policy policy(String slug) {
        Long org = CallerContext.require(slug, false).organizationId();
        return mapper.policy(policies.find(org).orElseThrow(() -> new ResourceNotFoundException("Document policy not found.")), files.usage(org));
    }

    @Override
    @Transactional
    public Policy updatePolicy(String slug, DocumentRequest.Policy input) {
        var caller = CallerContext.require(slug, true);
        var policy = policies.lock(caller.organizationId());
        if (policy.getVersion() != input.version()) throw new ObjectOptimisticLockingFailureException(DocumentPolicy.class, policy.getId());
        policy.setSeparateReviewer(input.separateReviewer());
        em.flush();
        StudentWriteLog.afterCommit(() -> log.info("operation=document_policy_save organizationId={} userId={}", caller.organizationId(), caller.userId()));
        return mapper.policy(policy, files.usage(caller.organizationId()));
    }
}
