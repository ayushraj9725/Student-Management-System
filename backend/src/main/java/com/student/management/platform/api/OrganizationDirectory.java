package com.student.management.platform.api;

import java.util.List;
import java.util.Optional;

/** Read-only, uncached platform data for tenant-specific decisions. */
public interface OrganizationDirectory {
    Optional<OrganizationProfile> findProfile(Long organizationId);

    record Institution(boolean suspended, boolean college) {}

    Optional<Institution> findInstitution(Long organizationId);

    /** Privacy deadlines also apply to suspended schools and disabled applications. */
    List<Long> retentionIdsAfter(long afterId);
}
