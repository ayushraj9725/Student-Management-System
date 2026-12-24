package com.student.management.students.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.ZonedDateTime;

/** Who revealed, previewed or downloaded student data, and when (append-only). */
@Entity
@Table(name = "sd_access_log")
@Getter
@Setter
@NoArgsConstructor
public class StudentAccessLog extends StudentLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "action", nullable = false, updatable = false, length = 20)
    private String action;

    @Column(name = "section", updatable = false, length = 30)
    private String section;

    @Column(name = "field_code", updatable = false, length = 80)
    private String fieldCode;

    @Column(name = "ip_address", updatable = false, length = 45)
    private String ipAddress;

    @Column(name = "accessed_at", nullable = false, updatable = false)
    private ZonedDateTime accessedAt;
}
