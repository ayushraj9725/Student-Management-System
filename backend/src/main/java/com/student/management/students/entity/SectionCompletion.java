package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Completion percent and plain-language missing items for one section; section OVERALL holds the total. */
@Entity
@Table(name = "sd_completion")
@Getter
@Setter
@NoArgsConstructor
public class SectionCompletion extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "section", nullable = false, updatable = false, length = 30)
    private String section;

    @Column(name = "percent", nullable = false)
    private int percent;

    @Column(name = "missing_items", columnDefinition = "TEXT")
    private String missingItems;
}
