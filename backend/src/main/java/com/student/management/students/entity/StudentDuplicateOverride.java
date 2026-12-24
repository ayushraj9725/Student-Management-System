package com.student.management.students.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.ZonedDateTime;

/** A student saved despite a "looks like an existing student" warning, with the reason (append-only). */
@Entity
@Table(name = "sd_duplicate_override")
@Getter
@Setter
@NoArgsConstructor
public class StudentDuplicateOverride extends StudentLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "matched_student_id", nullable = false, updatable = false)
    private Long matchedStudentId;

    @Column(name = "reason", nullable = false, updatable = false, length = 500)
    private String reason;

    @Column(name = "overridden_by", nullable = false, updatable = false)
    private Long overriddenBy;

    @Column(name = "overridden_at", nullable = false, updatable = false)
    private ZonedDateTime overriddenAt;
}
