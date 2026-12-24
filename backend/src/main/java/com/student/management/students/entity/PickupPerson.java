package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** An extra person authorised to collect the student. Many rows per student. */
@Entity
@Table(name = "sd_pickup_person")
@Getter
@Setter
@NoArgsConstructor
public class PickupPerson extends TenantScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "relation", length = 50)
    private String relation;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "photo_storage_key", length = 400)
    private String photoStorageKey;
}
