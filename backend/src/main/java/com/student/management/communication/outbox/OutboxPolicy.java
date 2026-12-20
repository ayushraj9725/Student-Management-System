package com.student.management.communication.outbox;

import java.time.Duration;

/**
 * Fixed operating limits of the transactional outbox (see docs/communication/technical_discussions).
 */
public final class OutboxPolicy {
    /** Jobs claimed per poll across all schools. */
    public static final int BATCH_SIZE = 50;
    /** One school can take at most this many jobs of a batch, so a busy school cannot starve the others. */
    public static final int PER_TENANT_CAP = 20;
    /** A job still PROCESSING after this long belongs to a crashed instance and is recovered. */
    public static final Duration STALE_AFTER = Duration.ofMinutes(5);
    /** Delay before retry after the 1st and 2nd failed attempt; the 3rd failure is a dead letter. */
    public static final Duration[] BACKOFF = {Duration.ofMinutes(1), Duration.ofMinutes(5)};
    public static final Duration KEEP_COMPLETED_JOBS = Duration.ofDays(7);
    public static final Duration KEEP_READ_NOTIFICATIONS = Duration.ofDays(180);
    /** Delivery logs hold recipient email addresses, so they are not kept forever. */
    public static final Duration KEEP_DELIVERY_LOGS = Duration.ofDays(180);
    /** Rows deleted per statement by the nightly retention sweep. */
    public static final int CLEANUP_BATCH = 1000;
    public static final int MAX_ERROR_LENGTH = 200;

    private OutboxPolicy() {}
}
