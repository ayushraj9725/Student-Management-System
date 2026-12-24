package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Who to call in an emergency, one row per student. May be a relative other than a parent. */
@Entity
@Table(name = "sd_emergency_contact")
@Getter
@Setter
@NoArgsConstructor
public class EmergencyContact extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "name", length = 200)
    private String name;

    @Column(name = "relation", length = 50)
    private String relation;

    @Column(name = "phone", length = 20)
    private String phone;
}
