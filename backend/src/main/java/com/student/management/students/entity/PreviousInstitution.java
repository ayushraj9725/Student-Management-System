package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import com.student.management.students.crypto.SensitiveTextConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Previous school or college section, one row per student. */
@Entity
@Table(name = "sd_previous_institution")
@Getter
@Setter
@NoArgsConstructor
public class PreviousInstitution extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    /** Empty until answered; this question is mandatory. */
    @Column(name = "first_time_admission")
    private Boolean firstTimeAdmission;

    @Column(name = "institution_name", length = 200)
    private String institutionName;

    @Column(name = "board_or_university", length = 100)
    private String boardOrUniversity;

    @Column(name = "last_class_completed", length = 100)
    private String lastClassCompleted;

    @Column(name = "last_year_attended", length = 20)
    private String lastYearAttended;

    @Column(name = "tc_number", length = 50)
    private String tcNumber;

    @Column(name = "tc_date")
    private LocalDate tcDate;

    @Column(name = "address_city", length = 300)
    private String addressCity;

    @Column(name = "medium_of_instruction", length = 50)
    private String mediumOfInstruction;

    @Column(name = "last_result", length = 100)
    private String lastResult;

    @Column(name = "reason_for_leaving", length = 500)
    private String reasonForLeaving;

    @Column(name = "languages_studied", length = 300)
    private String languagesStudied;

    @Column(name = "registration_number", length = 100)
    private String registrationNumber;

    @Column(name = "entrance_score", precision = 6, scale = 2)
    private BigDecimal entranceScore;

    @Column(name = "achievements", columnDefinition = "TEXT")
    private String achievements;

    @Column(name = "co_curricular_interests", length = 500)
    private String coCurricularInterests;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "learning_support_note", columnDefinition = "TEXT")
    private String learningSupportNote;
}
