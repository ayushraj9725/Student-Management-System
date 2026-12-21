package com.student.management.iam.repository;

import com.student.management.iam.api.AudienceMember;
import com.student.management.iam.api.GroupOption;
import com.student.management.iam.api.RoleOption;
import com.student.management.iam.entity.Membership;
import com.student.management.iam.enums.MembershipStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * Read-only audience projections. Memberships are unique per (user, organization), so each
 * user appears at most once per organization and keyset paging on user ID is stable.
 */
public interface AudienceDirectoryRepository extends Repository<Membership, Long> {

    @Query("""
            SELECT NEW com.student.management.iam.api.GroupOption(g.id, g.name, COUNT(m.id))
            FROM SchoolGroup g
            LEFT JOIN MembershipGroupMapping mg ON mg.groupId = g.id
            LEFT JOIN Membership m ON m.id = mg.membershipId
                                   AND m.organizationId = :organizationId
                                   AND m.status = :status
            WHERE g.organizationId = :organizationId
            GROUP BY g.id, g.name
            ORDER BY g.name ASC
            """)
    List<GroupOption> findGroupOptions(@Param("organizationId") Long organizationId,
                                       @Param("status") MembershipStatus status);

    @Query("""
            SELECT NEW com.student.management.iam.api.RoleOption(r.id, r.name)
            FROM Role r
            WHERE r.organizationId IS NULL OR r.organizationId = :organizationId
            ORDER BY r.name ASC
            """)
    List<RoleOption> findRoleOptions(@Param("organizationId") Long organizationId);

    @Query("""
            SELECT NEW com.student.management.iam.api.AudienceMember(u.id, u.fullName, u.email)
            FROM Membership m
            JOIN User u ON u.id = m.userId
            WHERE m.organizationId = :organizationId
              AND m.status = :status
              AND u.id > :afterUserId
            ORDER BY u.id ASC
            """)
    List<AudienceMember> findAll(@Param("organizationId") Long organizationId,
                                 @Param("status") MembershipStatus status,
                                 @Param("afterUserId") Long afterUserId,
                                 Pageable pageable);

    @Query("""
            SELECT NEW com.student.management.iam.api.AudienceMember(u.id, u.fullName, u.email)
            FROM Membership m
            JOIN User u ON u.id = m.userId
            WHERE m.organizationId = :organizationId
              AND m.status = :status
              AND u.id IN :userIds
              AND u.id > :afterUserId
            ORDER BY u.id ASC
            """)
    List<AudienceMember> findByUserIds(@Param("organizationId") Long organizationId,
                                       @Param("status") MembershipStatus status,
                                       @Param("userIds") Collection<Long> userIds,
                                       @Param("afterUserId") Long afterUserId,
                                       Pageable pageable);

    @Query("""
            SELECT NEW com.student.management.iam.api.AudienceMember(u.id, u.fullName, u.email)
            FROM Membership m
            JOIN User u ON u.id = m.userId
            WHERE m.organizationId = :organizationId
              AND m.status = :status
              AND u.id > :afterUserId
              AND EXISTS (
                  SELECT 1
                  FROM MembershipGroupMapping mg
                  JOIN SchoolGroup g ON g.id = mg.groupId
                  WHERE mg.membershipId = m.id
                    AND mg.groupId IN :groupIds
                    AND g.organizationId = :organizationId
              )
            ORDER BY u.id ASC
            """)
    List<AudienceMember> findByGroupIds(@Param("organizationId") Long organizationId,
                                        @Param("status") MembershipStatus status,
                                        @Param("groupIds") Collection<Long> groupIds,
                                        @Param("afterUserId") Long afterUserId,
                                        Pageable pageable);

    @Query("""
            SELECT NEW com.student.management.iam.api.AudienceMember(u.id, u.fullName, u.email)
            FROM Membership m
            JOIN User u ON u.id = m.userId
            WHERE m.organizationId = :organizationId
              AND m.status = :status
              AND u.id > :afterUserId
              AND (
                  EXISTS (
                      SELECT 1
                      FROM MemberRoleMapping mr
                      JOIN Role r ON r.id = mr.roleId
                      WHERE mr.membershipId = m.id
                        AND mr.roleId IN :roleIds
                        AND (r.organizationId IS NULL OR r.organizationId = :organizationId)
                  )
                  OR EXISTS (
                      SELECT 1
                      FROM MembershipGroupMapping mg
                      JOIN SchoolGroup g ON g.id = mg.groupId
                      JOIN GroupRoleMapping gr ON gr.groupId = g.id
                      JOIN Role gro ON gro.id = gr.roleId
                      WHERE mg.membershipId = m.id
                        AND g.organizationId = :organizationId
                        AND gr.roleId IN :roleIds
                        AND (gro.organizationId IS NULL OR gro.organizationId = :organizationId)
                  )
              )
            ORDER BY u.id ASC
            """)
    List<AudienceMember> findByRoleIds(@Param("organizationId") Long organizationId,
                                       @Param("status") MembershipStatus status,
                                       @Param("roleIds") Collection<Long> roleIds,
                                       @Param("afterUserId") Long afterUserId,
                                       Pageable pageable);
}
