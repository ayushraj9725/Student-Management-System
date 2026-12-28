package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import com.student.management.students.crypto.SensitiveTextConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Personal section, one row per student. Fields marked (S) in the design use the sensitive converter. */
@Entity
@Table(name = "sd_personal")
@Getter
@Setter
@NoArgsConstructor
public class PersonalDetails extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "name_as_per_govt_id", length = 300)
    private String nameAsPerGovtId;

    @Column(name = "nickname", length = 100)
    private String nickname;

    @Column(name = "name_local_script", length = 300)
    private String nameLocalScript;

    @Column(name = "dob_in_words", length = 300)
    private String dobInWords;

    @Column(name = "nationality_code", length = 40)
    private String nationalityCode;

    @Column(name = "mother_tongue_code", length = 40)
    private String motherTongueCode;

    @Column(name = "place_of_birth", length = 200)
    private String placeOfBirth;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "religion", columnDefinition = "TEXT")
    private String religion;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "social_category", columnDefinition = "TEXT")
    private String socialCategory;

    @Column(name = "category_benefit_claimed")
    private Boolean categoryBenefitClaimed;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "minority_status", columnDefinition = "TEXT")
    private String minorityStatus;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "blood_group", columnDefinition = "TEXT")
    private String bloodGroup;

    @Column(name = "identification_marks", length = 500)
    private String identificationMarks;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "special_needs", columnDefinition = "TEXT")
    private String specialNeeds;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "special_needs_type", columnDefinition = "TEXT")
    private String specialNeedsType;

    @Column(name = "birth_certificate_number", length = 50)
    private String birthCertificateNumber;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "government_id", columnDefinition = "TEXT")
    private String governmentId;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "pen", columnDefinition = "TEXT")
    private String pen;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "apaar", columnDefinition = "TEXT")
    private String apaar;

    @Column(name = "student_mobile", length = 20)
    private String studentMobile;

    @Column(name = "student_email", length = 150)
    private String studentEmail;

    @Column(name = "photo_document_id")
    private Long photoDocumentId;
}
