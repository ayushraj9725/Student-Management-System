package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import com.student.management.students.crypto.SensitiveTextConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.ZonedDateTime;

/** One row per student per document type: number, dates and verification status. Files are in StudentDocumentFile. */
@Entity
@Table(name = "sd_student_document")
@Getter
@Setter
@NoArgsConstructor
public class StudentDocument extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "document_type_id", nullable = false, updatable = false)
    private Long documentTypeId;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "document_number", length = 100)
    private String documentNumber;

    @Column(name = "issue_date")
    private LocalDate issueDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    /** PENDING, UPLOADED, VERIFIED, REJECTED or EXPIRED. */
    @Column(name = "status", nullable = false, length = 10)
    private String status = "PENDING";

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "verified_by")
    private Long verifiedBy;

    @Column(name = "verified_on")
    private ZonedDateTime verifiedOn;
}
