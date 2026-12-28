package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import com.student.management.students.crypto.SensitiveTextConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One student's value for one custom field. Goes through the sensitive converter (the service decides per field). */
@Entity
@Table(name = "sd_custom_field_value", uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "custom_field_id"}))
@Getter
@Setter
@NoArgsConstructor
public class CustomFieldValue extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "custom_field_id", nullable = false, updatable = false)
    private Long customFieldId;

    @Convert(converter = SensitiveTextConverter.class)
    @Column(name = "field_value", columnDefinition = "TEXT")
    private String fieldValue;
}
