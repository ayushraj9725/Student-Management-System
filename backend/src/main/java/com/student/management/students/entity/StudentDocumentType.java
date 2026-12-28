package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The tenant's document checklist (birth certificate, TC...). requirement is M, C or O. */
@Entity
@Table(name = "sd_document_type")
@Getter
@Setter
@NoArgsConstructor
public class StudentDocumentType extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "requirement", nullable = false, length = 1)
    private String requirement;

    @Column(name = "condition_note", length = 300)
    private String conditionNote;

    @Column(name = "sensitive", nullable = false)
    private boolean sensitive;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Version
    private long version;

    @Column(name = "condition_code", length = 30)
    private String conditionCode;

    @Column(name = "student_photo", nullable = false, updatable = false)
    private boolean studentPhoto;
}
