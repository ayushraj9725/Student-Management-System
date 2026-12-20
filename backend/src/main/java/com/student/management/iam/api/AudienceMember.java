package com.student.management.iam.api;

/**
 * Minimal read-only view of an ACTIVE school member that other modules may address.
 */
public record AudienceMember(Long userId, String fullName, String email) {}
