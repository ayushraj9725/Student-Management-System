package com.student.management.students.service.impl;

import com.student.management.exception.ResourceNotFoundException;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.dto.response.DocumentResponse.Download;
import com.student.management.students.dto.response.DocumentResponse.Link;
import com.student.management.students.entity.StudentDocument;
import com.student.management.students.entity.StudentDocumentFile;
import com.student.management.students.mapper.DocumentMapper;
import com.student.management.students.repository.StudentAccessLogRepository;
import com.student.management.students.repository.StudentDocumentFileRepository;
import com.student.management.students.service.DocumentTransferService;
import com.student.management.students.storage.FileStorage;
import com.student.management.students.validation.DocumentUpload;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class DocumentTransferServiceImpl implements DocumentTransferService {
    private static final int VALID_MINUTES = 5;
    private final Optional<FileStorage> storage;
    private final StudentDocumentFileRepository files;
    private final StudentAccessLogRepository access;
    private final DocumentMapper mapper;
    private final Environment environment;

    private FileStorage storage() {
        return storage.orElseThrow(() -> new IllegalStateException("Private document storage is not configured."));
    }

    @Override
    public StudentDocumentFile store(Caller caller, StudentDocument doc, DocumentUpload upload) {
        var provider = storage();
        String key = "org/%d/student/%d/%d/%s".formatted(caller.organizationId(), doc.getStudentId(), doc.getId(), UUID.randomUUID());
        provider.put(key, upload.bytes());
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) provider.discard(key);
            }
        });
        return files.save(mapper.newFile(caller, doc, key, upload.name(), upload.contentType(), upload.bytes().length,
                DocumentUpload.checksum(upload.bytes()), ZonedDateTime.now()));
    }

    /** Persist only a digest. Each link works on any instance for the same authenticated user and file. */
    @Override
    public Link issue(Caller caller, String slug, Long studentId, StudentDocumentFile file) {
        storage();
        String ticket = UUID.randomUUID().toString();
        var now = ZonedDateTime.now();
        access.save(mapper.access(caller, studentId, "DOCUMENT_LINK", digest(file, ticket), now));
        String url = "%s/%s/students/%d/documents/%d/files/%d/content?ticket=%s".formatted(
                environment.getProperty("api.prefix", "/api/v1"), slug, studentId, file.getStudentDocumentId(), file.getId(), ticket);
        return mapper.link(url, now.plusMinutes(VALID_MINUTES));
    }

    @Override
    public Download redeem(Caller caller, Long studentId, StudentDocumentFile file, String ticket) {
        var now = ZonedDateTime.now();
        if (ticket == null || ticket.length() != 36 || !access.validGrant(caller.organizationId(), caller.userId(), studentId,
                digest(file, ticket), now.minusMinutes(VALID_MINUTES))) {
            throw new ResourceNotFoundException("Download link not found or expired.");
        }
        byte[] bytes = read(caller, studentId, file);
        access.save(mapper.access(caller, studentId, "DOCUMENT_DOWNLOAD", "file." + file.getId(), now));
        return mapper.download(bytes, file);
    }

    @Override
    public byte[] reportPhoto(Caller caller, Long studentId, Long documentId, boolean reveal) {
        return files.photo(caller.organizationId(), studentId, documentId, reveal)
                .map(file -> read(caller, studentId, file)).orElse(null);
    }

    private byte[] read(Caller caller, Long studentId, StudentDocumentFile file) {
        String prefix = "org/%d/student/%d/%d/".formatted(caller.organizationId(), studentId, file.getStudentDocumentId());
        if (!file.getStorageKey().startsWith(prefix) || file.getStorageKey().contains("..")) {
            throw new ResourceNotFoundException("Document file not found.");
        }
        byte[] bytes = storage().read(file.getStorageKey());
        if (!DocumentUpload.checksum(bytes).equals(file.getChecksum())) throw new IllegalStateException("Document integrity check failed.");
        return bytes;
    }

    private String digest(StudentDocumentFile file, String ticket) {
        return DocumentUpload.checksum((file.getId() + ":" + ticket).getBytes(StandardCharsets.UTF_8));
    }
}
