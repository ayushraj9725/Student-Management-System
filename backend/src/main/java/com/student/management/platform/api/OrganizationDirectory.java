package com.student.management.platform.api;

import java.util.Optional;

/**
 * Public, read-only platform contract. Reads fresh data (no cache): callers use it when deciding
 * whether a school may send external messages.
 */
public interface OrganizationDirectory {
    Optional<OrganizationProfile> findProfile(Long organizationId);
}
