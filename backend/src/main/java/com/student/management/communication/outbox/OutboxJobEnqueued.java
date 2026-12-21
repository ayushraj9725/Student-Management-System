package com.student.management.communication.outbox;

/**
 * Published inside the enqueuing transaction; after it commits the engine is woken immediately
 * (fast path) instead of waiting for the next scheduled poll.
 */
public record OutboxJobEnqueued(Long jobId) {}
