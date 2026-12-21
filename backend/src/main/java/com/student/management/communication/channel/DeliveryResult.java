package com.student.management.communication.channel;

import com.student.management.communication.entity.DeliveryLog;

/**
 * Outcome of one delivery attempt. {@code errorCode} is a stable code, never provider text or PII.
 */
public record DeliveryResult(DeliveryLog.Status status, String providerName, String errorCode) {
    public static DeliveryResult sent(String provider) {
        return new DeliveryResult(DeliveryLog.Status.SENT, provider, null);
    }

    public static DeliveryResult skipped(String provider, String errorCode) {
        return new DeliveryResult(DeliveryLog.Status.SKIPPED, provider, errorCode);
    }

    public static DeliveryResult failed(String provider, String errorCode) {
        return new DeliveryResult(DeliveryLog.Status.FAILED, provider, errorCode);
    }

    /** Only FAILED attempts are worth retrying; skipped ones cannot succeed by retrying. */
    public boolean retryable() {
        return status == DeliveryLog.Status.FAILED;
    }
}
