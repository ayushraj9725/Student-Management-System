package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import com.student.management.students.crypto.SensitiveTextConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.ZonedDateTime;

/** A file version of a document. A new upload adds a row; older versions are kept. */
@Entity
@Table(name = "sd_document_file")
@Getter
@Setter
@NoArgsConstructor
public class StudentDocumentFile extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_document_id", nullable = false, updatable = false)
    private Long studentDocumentId;

    @Column(name = "storage_key", nullable = false, updatable = false, length = 400)
    private String storageKey;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "checksum", nullable = false, length = 64)
    private String checksum;

    @Column(name = "is_current", nullable = false)
    private boolean current = true;

    @Column(name = "uploaded_by", nullable = false, updatable = false)
    private Long uploadedBy;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private ZonedDateTime uploadedAt;

    @Column(length = 10)
    private String status;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "document_number", length = 100)
    private String documentNumber;

    @Column(name = "issue_date")
    private LocalDate issueDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "reviewed_at")
    private ZonedDateTime reviewedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;
}
