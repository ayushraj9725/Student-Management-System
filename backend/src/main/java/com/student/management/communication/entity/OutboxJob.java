package com.student.management.communication.entity;

import com.student.management.shared.entity.TenantScopedEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.ZonedDateTime;

@Entity
@Table(name = "comm_outbox_jobs", uniqueConstraints = @UniqueConstraint(
        name = "uk_comm_outbox_org_idempotency", columnNames = {"organization_id", "idempotency_key"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class OutboxJob extends TenantScopedEntity {
    public enum Type { FANOUT_ANNOUNCEMENT, FANOUT_EVENT, DISPATCH_EXTERNAL }
    public enum Status { PENDING, PROCESSING, COMPLETED, DEAD_LETTER }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, length = 50)
    private Type jobType;

    @Column(name = "reference_id")
    private Long referenceId;

    @Column(name = "idempotency_key", nullable = false, length = 150, updatable = false)
    private String idempotencyKey;

    @Column(name = "payload_json", nullable = false, columnDefinition = "TEXT")
    private String payloadJson;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Status status = Status.PENDING;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Builder.Default
    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = 3;

    @Builder.Default
    @Column(name = "next_retry_at", nullable = false)
    private ZonedDateTime nextRetryAt = ZonedDateTime.now();

    @Column(name = "locked_at")
    private ZonedDateTime lockedAt;

    @Column(name = "locked_by", length = 100)
    private String lockedBy;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;
}
