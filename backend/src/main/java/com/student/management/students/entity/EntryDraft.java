package com.student.management.students.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import com.student.management.students.crypto.SensitiveTextConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.UUID;

@Entity
@Table(name = "sd_entry_draft", uniqueConstraints = @UniqueConstraint(columnNames = {"organization_id", "owner_id", "reference"}))
@Getter @Setter @NoArgsConstructor
public class EntryDraft extends TenantScopedEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;
    @Column(nullable = false, updatable = false)
    private UUID reference;
    @Version
    private Long version;
    @Convert(converter = SensitiveTextConverter.class)
    @Column(length = 100000)
    private String payload;
    @Convert(converter = SensitiveTextConverter.class)
    @Column(length = 100000)
    private String attachments;
    @Column(name = "student_id")
    private Long studentId;
}
