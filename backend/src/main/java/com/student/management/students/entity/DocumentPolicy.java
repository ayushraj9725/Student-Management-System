package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "sd_document_policy", uniqueConstraints = @UniqueConstraint(columnNames = "organization_id"))
@Getter
@Setter
@NoArgsConstructor
public class DocumentPolicy extends TenantScopedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private long version;

    @Column(name = "separate_reviewer", nullable = false)
    private boolean separateReviewer;
}
