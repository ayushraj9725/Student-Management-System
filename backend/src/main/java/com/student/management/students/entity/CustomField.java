package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A tenant-defined extra field. Defined once per tenant, same for all its students. Max 20 per tenant. */
@Entity
@Table(name = "sd_custom_field", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"organization_id", "code"}),
        @UniqueConstraint(columnNames = {"organization_id", "active_slot"})})
@Getter
@Setter
@NoArgsConstructor
public class CustomField extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private long version;

    /** A retired field releases its slot but keeps its code and answers. */
    @Column(name = "active_slot")
    private Integer activeSlot;

    @Column(name = "code", nullable = false, updatable = false, length = 50)
    private String code;

    @Column(name = "label", nullable = false, length = 100)
    private String label;

    @Column(name = "section", nullable = false, length = 30)
    private String section;

    /** TEXT, NUMBER, DATE or DROPDOWN. Cannot change after creation. */
    @Column(name = "data_type", nullable = false, updatable = false, length = 10)
    private String dataType;

    @Column(name = "required", nullable = false)
    private boolean required;

    @Column(name = "help_text", length = 300)
    private String helpText;

    @Column(name = "default_value", length = 200)
    private String defaultValue;

    /** Dropdown choices, one per line. */
    @Column(name = "options", columnDefinition = "TEXT")
    private String options;

    @Column(name = "sensitive", nullable = false)
    private boolean sensitive;

    /** Retired = hidden, old values kept. */
    @Column(name = "retired", nullable = false)
    private boolean retired;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
