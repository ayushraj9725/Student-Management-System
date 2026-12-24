package com.student.management.students.entity;

import com.student.management.students.crypto.SensitiveTextConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.ZonedDateTime;

/** One row per changed field (append-only). Values of sensitive fields go through the sensitive converter. */
@Entity
@Table(name = "sd_change_log")
@Getter
@Setter
@NoArgsConstructor
public class StudentChangeLog extends StudentLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "section", nullable = false, updatable = false, length = 30)
    private String section;

    @Column(name = "field_code", nullable = false, updatable = false, length = 80)
    private String fieldCode;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "old_value", updatable = false, columnDefinition = "TEXT")
    private String oldValue;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "new_value", updatable = false, columnDefinition = "TEXT")
    private String newValue;

    @Column(name = "reason", updatable = false, length = 500)
    private String reason;

    @Column(name = "changed_by", nullable = false, updatable = false)
    private Long changedBy;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private ZonedDateTime changedAt;
}
