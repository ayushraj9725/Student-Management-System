package com.student.management.communication.api;

import java.util.Collection;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * Immutable descriptor defining who inside a tenant should receive a notification.
 */
public record AudienceSpec(
        AudienceTargetType targetType,
        List<Long> targetIds
) {
    public AudienceSpec {
        Objects.requireNonNull(targetType, "targetType must not be null");
        boolean requiresIds = switch (targetType) {
            case ALL_TENANT_USERS, ALL_TEACHERS, ALL_STUDENTS, ALL_PARENTS -> false;
            case SCHOOL_GROUPS, ROLES, INDIVIDUAL_USERS, STUDENTS_BY_CLASS_SECTION,
                    PARENTS_BY_CLASS_SECTION -> true;
        };
        if (targetIds == null) targetIds = List.of();
        if (requiresIds && targetIds.isEmpty()) {
            throw new IllegalArgumentException("Targeted audiences require at least one ID");
        }
        if (!requiresIds && !targetIds.isEmpty()) {
            throw new IllegalArgumentException("Whole audiences cannot specify IDs");
        }
        if (targetIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new IllegalArgumentException("Target IDs must be positive");
        }
        targetIds = List.copyOf(new LinkedHashSet<>(targetIds));
    }

    public static AudienceSpec allTenantUsers() {
        return new AudienceSpec(AudienceTargetType.ALL_TENANT_USERS, List.of());
    }

    public static AudienceSpec schoolGroups(Collection<Long> groupIds) {
        return new AudienceSpec(AudienceTargetType.SCHOOL_GROUPS, toList(groupIds));
    }

    public static AudienceSpec roles(Collection<Long> roleIds) {
        return new AudienceSpec(AudienceTargetType.ROLES, toList(roleIds));
    }

    public static AudienceSpec individualUsers(Collection<Long> userIds) {
        return new AudienceSpec(AudienceTargetType.INDIVIDUAL_USERS, toList(userIds));
    }

    public static AudienceSpec singleUser(Long userId) {
        Objects.requireNonNull(userId, "userId must not be null");
        return new AudienceSpec(AudienceTargetType.INDIVIDUAL_USERS, List.of(userId));
    }

    private static List<Long> toList(Collection<Long> ids) {
        return ids == null ? List.of() : new ArrayList<>(ids);
    }
}
