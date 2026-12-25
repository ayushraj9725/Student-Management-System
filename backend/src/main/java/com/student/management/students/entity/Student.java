package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import com.student.management.students.enums.StudentStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.ZonedDateTime;

/** The searchable student row. Every section table points back here. */
@Entity
@Table(name = "sd_student")
@Getter
@Setter
@NoArgsConstructor
public class Student extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The Student ID: generated once from the row id, permanent, never reused. */
    @Column(name = "student_code", nullable = false, length = 20)
    private String studentCode;

    @Column(name = "admission_number", length = 50)
    private String admissionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StudentStatus status = StudentStatus.APPLICANT;

    @Column(name = "standard_id", nullable = false)
    private Long standardId;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "middle_name", length = 100)
    private String middleName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @Column(name = "single_name", nullable = false)
    private boolean singleName;

    @Column(name = "full_name", nullable = false, length = 300)
    private String fullName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(name = "gender", nullable = false, length = 20)
    private String gender;

    @Column(name = "completion_percent", nullable = false)
    private int completionPercent;

    @Column(name = "ready_for_registration", nullable = false)
    private boolean readyForRegistration;

    @Column(name = "medical_alert", nullable = false)
    private boolean medicalAlert;

    @Column(name = "exit_date")
    private LocalDate exitDate;

    @Column(name = "pseudonymised_at")
    private ZonedDateTime pseudonymisedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}
