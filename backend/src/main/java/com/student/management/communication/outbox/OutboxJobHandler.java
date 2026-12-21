package com.student.management.communication.outbox;

import com.student.management.communication.entity.OutboxJob;

/**
 * Executes one kind of outbox job. Throw any exception to fail the attempt; the engine applies
 * backoff and dead-letter rules. Handlers must be safe to re-run (at-least-once delivery).
 */
public interface OutboxJobHandler {
    boolean handles(OutboxJob.Type type);

    void handle(ClaimedJob job);
}
