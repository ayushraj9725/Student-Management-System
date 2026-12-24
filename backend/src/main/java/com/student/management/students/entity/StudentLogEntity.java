package com.student.management.students.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Base for append-only Student Directory tables (status history, change log, access log, duplicate override).
 * They carry their own who/when columns instead of the audit columns, and the application never updates
 * or deletes their rows.
 */
@MappedSuperclass
@Getter
@Setter
@NoArgsConstructor
public abstract class StudentLogEntity {

    @Column(name = "organization_id", nullable = false, updatable = false)
    private Long organizationId;
}
