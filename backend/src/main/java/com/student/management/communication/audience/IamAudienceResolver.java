package com.student.management.communication.audience;

import com.student.management.communication.api.AudienceSpec;
import com.student.management.communication.api.AudienceTargetType;
import com.student.management.iam.api.AudienceDirectory;
import com.student.management.iam.api.AudienceMember;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Phase 1 resolver backed by IAM memberships, school groups and roles (ACTIVE members only).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IamAudienceResolver implements AudienceResolver {
    private final AudienceDirectory directory;

    @Override
    public boolean supports(AudienceTargetType targetType) {
        return switch (targetType) {
            case ALL_TENANT_USERS, SCHOOL_GROUPS, ROLES, INDIVIDUAL_USERS -> true;
            default -> false;
        };
    }

    @Override
    public List<AudienceRecipient> resolveChunk(Long organizationId, AudienceSpec spec, Long afterUserId, int limit) {
        if (!supports(spec.targetType())) {
            throw new IllegalArgumentException("Unsupported audience type for IAM resolver");
        }
        List<AudienceMember> members = switch (spec.targetType()) {
            case ALL_TENANT_USERS -> directory.findAllActive(organizationId, afterUserId, limit);
            case SCHOOL_GROUPS -> directory.findActiveByGroupIds(organizationId, spec.targetIds(), afterUserId, limit);
            case ROLES -> directory.findActiveByRoleIds(organizationId, spec.targetIds(), afterUserId, limit);
            case INDIVIDUAL_USERS -> directory.findActiveByUserIds(organizationId, spec.targetIds(), afterUserId, limit);
            default -> throw new IllegalStateException("Unreachable audience type");
        };
        log.debug("operation=audience_resolve type={} organizationId={} afterUserId={} returned={}",
                spec.targetType(), organizationId, afterUserId, members.size());
        return members.stream()
                .map(m -> new AudienceRecipient(m.userId(), m.fullName(), m.email()))
                .toList();
    }
}
