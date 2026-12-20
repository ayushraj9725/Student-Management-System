package com.student.management.iam.service.impl;

import com.student.management.iam.api.AudienceDirectory;
import com.student.management.iam.api.AudienceMember;
import com.student.management.iam.api.GroupOption;
import com.student.management.iam.api.RoleOption;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.repository.AudienceDirectoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AudienceDirectoryImpl implements AudienceDirectory {
    private final AudienceDirectoryRepository members;

    @Override
    public List<AudienceMember> findAllActive(Long organizationId, Long afterUserId, int limit) {
        var page = page(organizationId, afterUserId, limit);
        return logged("all", organizationId,
                members.findAll(organizationId, MembershipStatus.ACTIVE, afterUserId, page));
    }

    @Override
    public List<AudienceMember> findActiveByUserIds(Long organizationId, Collection<Long> userIds,
                                                    Long afterUserId, int limit) {
        var page = page(organizationId, afterUserId, limit);
        requireIds(userIds);
        return logged("users", organizationId,
                members.findByUserIds(organizationId, MembershipStatus.ACTIVE, userIds, afterUserId, page));
    }

    @Override
    public List<AudienceMember> findActiveByGroupIds(Long organizationId, Collection<Long> groupIds,
                                                     Long afterUserId, int limit) {
        var page = page(organizationId, afterUserId, limit);
        requireIds(groupIds);
        return logged("groups", organizationId,
                members.findByGroupIds(organizationId, MembershipStatus.ACTIVE, groupIds, afterUserId, page));
    }

    @Override
    public List<AudienceMember> findActiveByRoleIds(Long organizationId, Collection<Long> roleIds,
                                                    Long afterUserId, int limit) {
        var page = page(organizationId, afterUserId, limit);
        requireIds(roleIds);
        return logged("roles", organizationId,
                members.findByRoleIds(organizationId, MembershipStatus.ACTIVE, roleIds, afterUserId, page));
    }

    @Override
    public List<GroupOption> listGroups(Long organizationId) {
        requireSchool(organizationId);
        return members.findGroupOptions(organizationId, MembershipStatus.ACTIVE);
    }

    @Override
    public List<RoleOption> listRoles(Long organizationId) {
        requireSchool(organizationId);
        return members.findRoleOptions(organizationId);
    }

    private void requireSchool(Long organizationId) {
        if (organizationId == null || organizationId <= 0) {
            throw new IllegalArgumentException("organizationId must be positive");
        }
    }

    private PageRequest page(Long organizationId, Long afterUserId, int limit) {
        if (organizationId == null || organizationId <= 0) {
            throw new IllegalArgumentException("organizationId must be positive");
        }
        if (afterUserId == null || afterUserId < 0) {
            throw new IllegalArgumentException("afterUserId must be zero or positive");
        }
        if (limit < 1 || limit > MAX_CHUNK) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_CHUNK);
        }
        return PageRequest.of(0, limit);
    }

    private void requireIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new IllegalArgumentException("At least one positive ID is required");
        }
    }

    private List<AudienceMember> logged(String scope, Long organizationId, List<AudienceMember> result) {
        log.debug("operation=audience_directory scope={} organizationId={} returned={}",
                scope, organizationId, result.size());
        return result;
    }
}
