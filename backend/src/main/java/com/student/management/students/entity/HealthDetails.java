package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import com.student.management.students.crypto.SensitiveTextConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Health section, one row per student. Every text column is sensitive. */
@Entity
@Table(name = "sd_health")
@Getter
@Setter
@NoArgsConstructor
public class HealthDetails extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    /** Empty until answered; this question is mandatory. */
    @Column(name = "emergency_treatment_consent")
    private Boolean emergencyTreatmentConsent;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "hospital_doctor_name", columnDefinition = "TEXT")
    private String hospitalDoctorName;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "hospital_doctor_phone", columnDefinition = "TEXT")
    private String hospitalDoctorPhone;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "allergies", columnDefinition = "TEXT")
    private String allergies;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "chronic_conditions", columnDefinition = "TEXT")
    private String chronicConditions;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "medication", columnDefinition = "TEXT")
    private String medication;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "vaccination_note", columnDefinition = "TEXT")
    private String vaccinationNote;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "vision_hearing_speech", columnDefinition = "TEXT")
    private String visionHearingSpeech;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "disability_type", columnDefinition = "TEXT")
    private String disabilityType;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "disability_percent", columnDefinition = "TEXT")
    private String disabilityPercent;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "disability_certificate_details", columnDefinition = "TEXT")
    private String disabilityCertificateDetails;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "support_plan", columnDefinition = "TEXT")
    private String supportPlan;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "dietary_restrictions", columnDefinition = "TEXT")
    private String dietaryRestrictions;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "insurance_provider", columnDefinition = "TEXT")
    private String insuranceProvider;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "insurance_policy_number", columnDefinition = "TEXT")
    private String insurancePolicyNumber;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "counselling_note", columnDefinition = "TEXT")
    private String counsellingNote;
}
