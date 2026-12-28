package com.student.management.students.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Base for append-only Student Directory tables (status history, change log, access log, duplicate override).
 * Events and their who/when columns are retained. Only retention can scrub free text and old/new values.
 */
@MappedSuperclass
@Getter
@Setter
@NoArgsConstructor
public abstract class StudentLogEntity {

    @Column(name = "organization_id", nullable = false, updatable = false)
    private Long organizationId;
}
