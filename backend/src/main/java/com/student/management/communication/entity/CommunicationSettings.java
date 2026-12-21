package com.student.management.communication.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "comm_tenant_settings", uniqueConstraints =
        @UniqueConstraint(name = "uk_comm_settings_org", columnNames = "organization_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class CommunicationSettings extends TenantScopedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Column(name = "sender_display_name", nullable = false, length = 150)
    private String senderDisplayName;

    @Column(name = "reply_to_email", length = 150)
    private String replyToEmail;

    @Builder.Default
    @Column(name = "email_sync_enabled", nullable = false)
    private boolean emailSyncEnabled = true;

    @Column(name = "whatsapp_sync_enabled", nullable = false)
    private boolean whatsappSyncEnabled;

    @Column(name = "sms_sync_enabled", nullable = false)
    private boolean smsSyncEnabled;
}
