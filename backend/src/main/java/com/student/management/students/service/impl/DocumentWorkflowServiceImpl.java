package com.student.management.students.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.dto.request.DocumentRequest.Review;
import com.student.management.students.dto.request.DocumentRequest.Upload;
import com.student.management.students.dto.response.DocumentResponse.Change;
import com.student.management.students.entity.*;
import com.student.management.students.mapper.DocumentMapper;
import com.student.management.students.repository.*;
import com.student.management.students.service.*;
import com.student.management.students.util.StudentWriteLog;
import com.student.management.students.validation.DocumentRules;
import com.student.management.students.validation.DocumentUpload;
import com.student.management.students.validation.ProfileFields;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

import static com.student.management.students.security.StudentSection.DOCUMENTS;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class DocumentWorkflowServiceImpl implements DocumentWorkflowService {
    private final StudentDocumentRepository documents;
    private final StudentDocumentFileRepository files;
    private final DocumentPolicyRepository policies;
    private final PersonalDetailsRepository personal;
    private final DocumentTransferService transfer;
    private final ProfileCompletionService completion;
    private final StudentHistoryService history;
    private final DocumentMapper mapper;
    private final EntityManager em;

    @Override
    public Change upload(Caller caller, Student student, StudentDocumentType type, Upload input, DocumentUpload content) {
        DocumentRules.checkFileType(type, content.contentType());
        Long org = caller.organizationId(), id = student.getId();
        var doc = documents.byType(org, id, type.getId()).orElseGet(() -> mapper.newDocument(org, id, type.getId()));
        String before = DocumentRules.status(doc.getStatus(), doc.getExpiryDate(), LocalDate.now());
        if (doc.getId() != null) {
            files.current(org, doc.getId()).ifPresent(old -> {
                old.setCurrent(false);
                old.setStatus(before);
            });
        }
        mapper.replace(doc, input);
        if (doc.getId() == null) documents.save(doc);
        var file = transfer.store(caller, doc, content);
        if (type.isStudentPhoto()) personal.findByOrganizationIdAndStudentId(org, id).setPhotoDocumentId(doc.getId());
        return finish(caller, student, file, before);
    }

    @Override
    public Change review(Caller caller, Student student, StudentDocumentType type, StudentDocument doc, Review input) {
        var now = ZonedDateTime.now();
        if (!"UPLOADED".equals(DocumentRules.status(doc.getStatus(), doc.getExpiryDate(), now.toLocalDate()))) {
            throw new BadRequestException("Only an unexpired upload can be reviewed.");
        }
        var file = files.current(caller.organizationId(), doc.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Current file not found."));
        if ("REJECTED".equals(input.status())) {
            if (input.reason() == null || input.reason().isBlank() || input.reason().indexOf(0) >= 0) {
                throw new BadRequestException("A reason is required to reject a document.");
            }
            doc.setRejectionReason(input.reason().strip());
            file.setRejectionReason(doc.getRejectionReason());
        } else {
            DocumentRules.checkFileType(type, file.getContentType());
            if (file.getUploadedBy().equals(caller.userId()) && policies.find(caller.organizationId()).orElseThrow().isSeparateReviewer()) {
                throw new ForbiddenException("Another staff member must verify this document.");
            }
            doc.setVerifiedBy(caller.userId());
            doc.setVerifiedOn(now);
        }
        doc.setStatus(input.status());
        file.setStatus(input.status());
        file.setReviewedBy(caller.userId());
        file.setReviewedAt(now);
        return finish(caller, student, file, "UPLOADED");
    }

    private Change finish(Caller caller, Student student, StudentDocumentFile file, String before) {
        var version = mapper.version(file, LocalDate.now());
        var change = new ProfileFields.Change("documents.file." + file.getId(), before, version.status());
        history.record(caller, student.getId(), DOCUMENTS, List.of(change), null);
        completion.refresh(student, completion.prepare(student, DOCUMENTS));
        student.setUpdatedAt(ZonedDateTime.now());
        em.flush();
        StudentWriteLog.afterCommit(() -> log.info("operation=document_save organizationId={} userId={} studentId={} fileId={} status={}",
                caller.organizationId(), caller.userId(), student.getId(), file.getId(), version.status()));
        return mapper.change(student.getVersion(), file.getStudentDocumentId(), version);
    }
}
