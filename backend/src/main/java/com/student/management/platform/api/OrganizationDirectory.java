package com.student.management.platform.api;

import java.util.Optional;

/** Read-only, uncached platform data for tenant-specific decisions. */
public interface OrganizationDirectory {
    Optional<OrganizationProfile> findProfile(Long organizationId);

    record Institution(boolean suspended, boolean college) {}

    Optional<Institution> findInstitution(Long organizationId);
}
