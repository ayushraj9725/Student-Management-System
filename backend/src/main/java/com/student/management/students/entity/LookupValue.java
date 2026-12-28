package com.student.management.students.entity;

import com.student.management.shared.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Dropdown value. organizationId is empty for a global value (shared by every tenant) and set for a value a
 * tenant added itself, so this entity does not use TenantScopedEntity.
 */
@Entity
@Table(name = "sd_lookup_value", uniqueConstraints = @UniqueConstraint(columnNames = {"organization_id", "list_code", "code"}))
@Getter
@Setter
@NoArgsConstructor
public class LookupValue extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private long version;

    @Column(name = "organization_id", updatable = false)
    private Long organizationId;

    @Column(name = "list_code", nullable = false, updatable = false, length = 40)
    private String listCode;

    @Column(name = "code", nullable = false, updatable = false, length = 40)
    private String code;

    @Column(name = "label", nullable = false, length = 150)
    private String label;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "active", nullable = false)
    private boolean active = true;
}
