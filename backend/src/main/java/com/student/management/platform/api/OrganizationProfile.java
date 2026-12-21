package com.student.management.platform.api;

/**
 * Minimal read-only school facts other modules may rely on.
 */
public record OrganizationProfile(Long id, String name, String slug, boolean suspended, boolean communicationEnabled) {}
