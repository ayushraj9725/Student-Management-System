package com.student.management.students.service.impl;

import com.student.management.exception.ForbiddenException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.DocumentRequest.Review;
import com.student.management.students.dto.request.DocumentRequest.Upload;
import com.student.management.students.dto.response.DocumentResponse.*;
import com.student.management.students.entity.*;
import com.student.management.students.mapper.DocumentMapper;
import com.student.management.students.repository.*;
import com.student.management.students.service.*;
import com.student.management.students.validation.DocumentRules;
import com.student.management.students.validation.DocumentUpload;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.student.management.students.security.StudentSection.DOCUMENTS;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudentDocumentServiceImpl implements StudentDocumentService {
    private final StudentDirectoryService directory;
    private final StudentRepository students;
    private final StudentDocumentRepository documents;
    private final StudentDocumentFileRepository files;
    private final StudentDocumentTypeRepository types;
    private final StudentAccessLogRepository access;
    private final DocumentTransferService transfer;
    private final DocumentWorkflowService workflow;
    private final PermissionChecker perm;
    private final DocumentMapper mapper;

    private Caller authorize(String slug, boolean edit) {
        var caller = CallerContext.require(slug, edit);
        if (perm.has("student:update") || perm.has(DOCUMENTS.updatePermission())) return caller;
        if (!edit && (perm.has("student:read") || perm.has(DOCUMENTS.readPermission()))) return caller;
        throw new ForbiddenException("You do not have permission for this section.");
    }

    private StudentDocumentType type(Caller caller, Long typeId, boolean edit) {
        var found = edit ? types.forUpload(caller.organizationId(), typeId) : types.find(caller.organizationId(), typeId);
        var type = found.filter(t -> !edit || t.isActive())
                .orElseThrow(() -> new ResourceNotFoundException("Document type not found."));
        if (type.isSensitive() && !perm.has("student:reveal")) throw new ForbiddenException("Sensitive document access required.");
        return type;
    }

    @Override
    @Transactional
    public Checklist checklist(String slug, Long studentId) {
        var caller = authorize(slug, false);
        var student = directory.requireStudent(caller, studentId);
        var today = LocalDate.now();
        boolean reveal = perm.has("student:reveal");
        var current = files.currentFiles(caller.organizationId(), studentId).stream()
                .collect(Collectors.toMap(StudentDocumentFile::getStudentDocumentId, Function.identity()));
        var items = types.checklist(caller.organizationId(), List.of(studentId)).stream().map(row -> {
            var check = DocumentRules.check(row, today);
            boolean restricted = row.type().isSensitive() && !reveal;
            Long doc = restricted ? null : row.documentId();
            return mapper.item(row.type(), DocumentRules.required(row), doc, check.status(),
                    doc == null ? null : mapper.version(current.get(doc), today));
        }).toList();
        if (items.stream().anyMatch(item -> item.type().sensitive() && item.file() != null)) {
            access.save(mapper.access(caller, studentId, "DOCUMENT_REVEAL", "checklist", ZonedDateTime.now()));
        }
        return mapper.checklist(student.getVersion(), items);
    }

    private Student lock(Caller caller, Long id, Long version) {
        var student = students.lockProfile(caller.organizationId(), id)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
        if (!student.getVersion().equals(version)) throw new ObjectOptimisticLockingFailureException(Student.class, id);
        return student;
    }

    @Override
    @Transactional
    public Change upload(String slug, Long studentId, Long typeId, Upload input) {
        var caller = authorize(slug, true);
        var content = DocumentUpload.validate(input);
        var student = lock(caller, studentId, input.version());
        var type = type(caller, typeId, true);
        return workflow.upload(caller, student, type, input, content);
    }

    @Override
    @Transactional
    public Change review(String slug, Long studentId, Long documentId, Review input) {
        var caller = authorize(slug, true);
        var student = lock(caller, studentId, input.version());
        var doc = documents.find(caller.organizationId(), studentId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found."));
        var type = type(caller, doc.getDocumentTypeId(), true);
        return workflow.review(caller, student, type, doc, input);
    }

    private StudentDocumentType readableType(Caller caller, Long studentId, Long documentId) {
        directory.requireStudent(caller, studentId);
        var doc = documents.find(caller.organizationId(), studentId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found."));
        return type(caller, doc.getDocumentTypeId(), false);
    }

    @Override
    @Transactional
    public PageResponse<FileVersion> versions(String slug, Long studentId, Long documentId, int page, int size) {
        var caller = authorize(slug, false);
        var type = readableType(caller, studentId, documentId);
        if (type.isSensitive()) access.save(mapper.access(caller, studentId, "DOCUMENT_REVEAL", "versions." + documentId, ZonedDateTime.now()));
        var today = LocalDate.now();
        return PageResponse.of(files.history(caller.organizationId(), documentId, CallerContext.page(page, size)),
                file -> mapper.version(file, today));
    }

    private StudentDocumentFile file(Caller caller, Long documentId, Long fileId) {
        return files.find(caller.organizationId(), documentId, fileId)
                .orElseThrow(() -> new ResourceNotFoundException("Document file not found."));
    }

    @Override
    @Transactional
    public Link link(String slug, Long studentId, Long documentId, Long fileId) {
        var caller = authorize(slug, false);
        readableType(caller, studentId, documentId);
        return transfer.issue(caller, slug, studentId, file(caller, documentId, fileId));
    }

    @Override
    @Transactional
    public Download download(String slug, Long studentId, Long documentId, Long fileId, String ticket) {
        var caller = authorize(slug, false);
        readableType(caller, studentId, documentId);
        return transfer.redeem(caller, studentId, file(caller, documentId, fileId), ticket);
    }
}
