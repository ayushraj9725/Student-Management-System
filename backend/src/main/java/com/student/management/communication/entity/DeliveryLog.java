package com.student.management.communication.entity;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.ZonedDateTime;

@Entity
@Table(name = "comm_delivery_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class DeliveryLog extends TenantScopedEntity {
    public enum Status { QUEUED, SENT, FAILED, SKIPPED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private NotificationSourceType sourceType;

    @Column(name = "source_id")
    private Long sourceId;

    @Column(name = "event_code", length = 100)
    private String eventCode;

    @Column(name = "recipient_user_id")
    private Long recipientUserId;

    @Column(name = "recipient_address", nullable = false, length = 200)
    private String recipientAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationChannel channel;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Status status = Status.QUEUED;

    @Column(name = "provider_name", length = 50)
    private String providerName;

    @Column(name = "provider_message_id", length = 150)
    private String providerMessageId;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "sent_at")
    private ZonedDateTime sentAt;
}
