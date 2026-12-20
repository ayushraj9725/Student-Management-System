package com.student.management.communication.entity;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.shared.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "comm_templates", uniqueConstraints = @UniqueConstraint(
        columnNames = {"organization_id", "template_key", "channel"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class CommunicationTemplate extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Setter(AccessLevel.NONE)
    @Column(name = "organization_id", updatable = false)
    private Long organizationId;

    @Column(name = "template_key", nullable = false, length = 100, updatable = false)
    private String templateKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private NotificationChannel channel;

    @Column(name = "subject_template")
    private String subjectTemplate;

    @Column(name = "body_template", nullable = false, columnDefinition = "TEXT")
    private String bodyTemplate;

    @Column(name = "external_template_id", length = 150)
    private String externalTemplateId;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
