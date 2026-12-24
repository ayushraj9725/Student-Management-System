package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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
}
