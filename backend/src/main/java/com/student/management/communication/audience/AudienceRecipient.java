package com.student.management.communication.audience;

/**
 * Verified recipient resolved for one organization. Email may be null (in-app only).
 */
public record AudienceRecipient(Long userId, String fullName, String email) {}
