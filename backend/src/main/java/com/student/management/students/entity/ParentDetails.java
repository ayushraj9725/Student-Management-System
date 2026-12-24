package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import com.student.management.students.crypto.SensitiveTextConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Parents section: at most two rows per student (FATHER and MOTHER). */
@Entity
@Table(name = "sd_parent")
@Getter
@Setter
@NoArgsConstructor
public class ParentDetails extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    /** FATHER or MOTHER. */
    @Column(name = "relationship", nullable = false, updatable = false, length = 10)
    private String relationship;

    @Column(name = "full_name", length = 200)
    private String fullName;

    @Column(name = "mobile", length = 20)
    private String mobile;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @Column(name = "is_fee_payer", nullable = false)
    private boolean feePayer;

    @Column(name = "qualification", length = 100)
    private String qualification;

    @Column(name = "occupation", length = 100)
    private String occupation;

    @Column(name = "organisation_designation", length = 200)
    private String organisationDesignation;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "annual_income", columnDefinition = "TEXT")
    private String annualIncome;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "government_id", columnDefinition = "TEXT")
    private String governmentId;

    @Column(name = "address_text", length = 500)
    private String addressText;

    @Column(name = "photo_storage_key", length = 400)
    private String photoStorageKey;

    @Column(name = "can_pickup", nullable = false)
    private boolean canPickup;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "custody_note", columnDefinition = "TEXT")
    private String custodyNote;

    @Column(name = "preferred_language", length = 30)
    private String preferredLanguage;

    @Column(name = "preferred_channel", length = 20)
    private String preferredChannel;
}
