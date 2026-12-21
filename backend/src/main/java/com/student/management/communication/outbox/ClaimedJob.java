package com.student.management.communication.outbox;

import com.student.management.communication.entity.OutboxJob;

/**
 * Immutable copy of a claimed job so workers never touch a detached entity.
 */
public record ClaimedJob(Long id, Long organizationId, OutboxJob.Type type, Long referenceId,
                         String payloadJson, int attempt, int maxAttempts) {
    public boolean lastAttempt() {
        return attempt >= maxAttempts;
    }
}
