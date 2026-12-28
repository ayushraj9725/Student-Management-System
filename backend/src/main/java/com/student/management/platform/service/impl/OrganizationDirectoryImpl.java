package com.student.management.platform.service.impl;

import com.student.management.platform.api.OrganizationDirectory;
import com.student.management.platform.api.OrganizationProfile;
import com.student.management.platform.enums.OrganizationStatus;
import com.student.management.platform.repository.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrganizationDirectoryImpl implements OrganizationDirectory {
    private static final String COMMUNICATION = "COMMUNICATION";
    private final OrganizationRepository organizations;

    @Override
    public List<Long> retentionIdsAfter(long afterId) {
        return organizations.retentionIdsAfter(afterId, PageRequest.of(0, 100));
    }

    @Override
    public Optional<Institution> findInstitution(Long organizationId) {
        return organizations.findInstitution(organizationId);
    }

    @Override
    public Optional<OrganizationProfile> findProfile(Long organizationId) {
        if (organizationId == null || organizationId <= 0) return Optional.empty();
        return organizations.findTenantSummary(organizationId).map(summary -> new OrganizationProfile(
                summary.getId(), summary.getName(), summary.getSlug(),
                OrganizationStatus.SUSPENDED.equals(summary.getStatus()),
                organizations.countEnabledApplication(organizationId, COMMUNICATION) > 0));
    }
}
