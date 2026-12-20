package com.student.management.iam.api;

import java.util.Collection;
import java.util.List;

/**
 * Public, read-only IAM contract for resolving who can receive a message.
 * Every method returns only ACTIVE members of the given organization, ordered by user ID,
 * starting after {@code afterUserId} (keyset pagination), with at most {@code limit} rows.
 */
public interface AudienceDirectory {
    int MAX_CHUNK = 200;

    List<AudienceMember> findAllActive(Long organizationId, Long afterUserId, int limit);

    List<AudienceMember> findActiveByUserIds(Long organizationId, Collection<Long> userIds, Long afterUserId, int limit);

    List<AudienceMember> findActiveByGroupIds(Long organizationId, Collection<Long> groupIds, Long afterUserId, int limit);

    List<AudienceMember> findActiveByRoleIds(Long organizationId, Collection<Long> roleIds, Long afterUserId, int limit);

    /** Groups of this school with their ACTIVE member counts, ordered by name (for audience pickers). */
    List<GroupOption> listGroups(Long organizationId);

    /** Roles this school can address (its own plus platform templates), ordered by name. */
    List<RoleOption> listRoles(Long organizationId);
}
