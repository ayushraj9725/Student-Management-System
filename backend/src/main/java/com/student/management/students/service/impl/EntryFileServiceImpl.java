package com.student.management.students.service.impl;

import com.student.management.exception.*;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.dto.request.DocumentRequest.Upload;
import com.student.management.students.dto.response.EntryResponse.File;
import com.student.management.students.entity.*;
import com.student.management.students.repository.*;
import com.student.management.students.service.*;
import com.student.management.students.storage.FileStorage;
import com.student.management.students.util.StudentWriteLog;
import com.student.management.students.validation.DocumentRules;
import com.student.management.students.validation.DocumentUpload;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class EntryFileServiceImpl implements EntryFileService {
    private final Optional<FileStorage> storage;
    private final ObjectMapper json;
    private final StudentDocumentTypeRepository types;
    private final StudentRepository students;
    private final PermissionChecker perm;
    private final DocumentWorkflowService workflow;

    private record Attachment(Long typeId, String key, String name, String mime, String checksum,
                              String number, LocalDate issued, LocalDate expires) {}

    private List<Attachment> attachments(EntryDraft draft) {
        return draft.getAttachments() == null ? List.of() : Arrays.asList(json.readValue(draft.getAttachments(), Attachment[].class));
    }

    private FileStorage provider() {
        return storage.orElseThrow(() -> new IllegalStateException("Private document storage is not configured."));
    }

    private void authorize() {
        if (!perm.has("student:update") && !perm.has("student:documents:update")) {
            throw new ForbiddenException("Document access required.");
        }
    }

    private void check(StudentDocumentType type) {
        if (type.isSensitive() && !perm.has("student:reveal")) throw new ForbiddenException("Sensitive document access required.");
    }

    private StudentDocumentType type(EntryDraft draft, Long typeId) {
        authorize();
        var type = types.forUpload(draft.getOrganizationId(), typeId).filter(StudentDocumentType::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Document type not found."));
        check(type);
        return type;
    }

    public List<File> files(EntryDraft draft) {
        var items = attachments(draft);
        if (items.isEmpty()) return List.of();
        authorize();
        var available = new HashMap<Long, StudentDocumentType>();
        types.list(draft.getOrganizationId()).forEach(t -> available.put(t.getId(), t));
        return items.stream().map(a -> {
            var t = available.get(a.typeId());
            if (t == null) throw new ResourceNotFoundException("Document type not found.");
            check(t);
            return new File(a.typeId(), a.name());
        }).toList();
    }

    public void replace(EntryDraft draft, Long typeId, Upload input) {
        authorize();
        var items = new ArrayList<>(attachments(draft));
        items.removeIf(a -> {
            if (!typeId.equals(a.typeId())) return false;
            StudentWriteLog.afterCommit(() -> provider().discard(a.key()));
            return true;
        });
        if (input != null) {
            var type = type(draft, typeId);
            var content = DocumentUpload.validate(input);
            DocumentRules.checkFileType(type, content.contentType());
            String key = "org/" + draft.getOrganizationId() + "/draft/" + UUID.randomUUID();
            var store = provider();
            store.put(key, content.bytes());
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) store.discard(key);
                }
            });
            items.add(new Attachment(typeId, key, content.name(), content.contentType(), DocumentUpload.checksum(content.bytes()),
                    input.documentNumber(), input.issueDate(), input.expiryDate()));
        }
        String value = json.writeValueAsString(items);
        if (value.length() > 100000) throw new BadRequestException("Too many draft documents.");
        draft.setAttachments(value);
    }

    public void publish(Caller caller, EntryDraft draft, Long studentId) {
        var items = attachments(draft);
        if (items.isEmpty()) return;
        var student = students.lockProfile(caller.organizationId(), studentId).orElseThrow();
        for (var a : items) {
            var type = type(draft, a.typeId());
            byte[] bytes = provider().read(a.key());
            if (!DocumentUpload.checksum(bytes).equals(a.checksum())) throw new BadRequestException("Replace the draft document.");
            var input = new Upload(student.getVersion(), null, a.number(), a.issued(), a.expires());
            workflow.upload(caller, student, type, input, new DocumentUpload(a.name(), a.mime(), bytes));
        }
        clear(draft);
    }

    public void clear(EntryDraft draft) {
        for (var file : attachments(draft)) StudentWriteLog.afterCommit(() -> provider().discard(file.key()));
        draft.setAttachments(null);
    }
}
