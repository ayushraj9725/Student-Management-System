package com.student.management.iam.api;

/**
 * Real result of one email send attempt.
 * SENT: the provider accepted the message. NOT_CONFIGURED: no provider is configured, nothing was sent.
 * FAILED: the provider threw an error.
 */
public enum EmailSendOutcome {
    SENT,
    NOT_CONFIGURED,
    FAILED
}
