package com.student.management.communication.controller;

import com.student.management.communication.outbox.SchoolFixture;
import com.student.management.iam.entity.*;
import com.student.management.iam.repository.*;
import com.student.management.iam.security.jwt.JwtTokenProvider;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Gives users of a {@link SchoolFixture.School} real roles and login tokens, and removes them afterwards.
 */
public final class CommunicationApiFixture {
    private final EntityManager em;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final JwtTokenProvider jwt;
    private final PermissionRepository permissions;
    private final List<Long> roleIds = new ArrayList<>();

    public CommunicationApiFixture(EntityManager em, JdbcTemplate jdbc, PlatformTransactionManager manager,
                                   JwtTokenProvider jwt, PermissionRepository permissions) {
        this.em = em;
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(manager);
        this.jwt = jwt;
        this.permissions = permissions;
    }

    /** Gives the user a role holding exactly these permission codes (none = no role at all). */
    public void grant(SchoolFixture.School school, Long userId, String... permissionCodes) {
        if (permissionCodes.length == 0) return;
        tx.executeWithoutResult(s -> {
            Role role = Role.builder().organizationId(school.id()).name("R" + System.nanoTime()).description("test").build();
            em.persist(role);
            roleIds.add(role.getId());
            for (String code : permissionCodes) {
                em.persist(RolePermission.builder().roleId(role.getId())
                        .permissionId(permissions.findByCode(code).orElseThrow().getId()).build());
            }
            em.persist(new MemberRoleMapping(membershipId(userId, school.id()), role.getId()));
        });
    }

    public Long membershipId(Long userId, Long orgId) {
        return em.createQuery("SELECT m.id FROM Membership m WHERE m.userId = :u AND m.organizationId = :o", Long.class)
                .setParameter("u", userId).setParameter("o", orgId).getSingleResult();
    }

    public String token(SchoolFixture.School school, Long userId) {
        String username = jdbc.queryForObject("SELECT username FROM users WHERE id = ?", String.class, userId);
        return "Bearer " + jwt.generateAccessToken(userId, username, username + "@school.example", "STAFF", false,
                Map.of("org_id", school.id(), "org_slug", school.slug()));
    }

    public Long group(SchoolFixture.School school, String name, Long... memberUserIds) {
        return tx.execute(s -> {
            SchoolGroup group = new SchoolGroup(school.id(), name, null);
            em.persist(group);
            for (Long userId : memberUserIds) {
                em.persist(new MembershipGroupMapping(membershipId(userId, school.id()), group.getId()));
            }
            return group.getId();
        });
    }

    public void cleanup(SchoolFixture.School... schools) {
        roleIds.forEach(id -> {
            jdbc.update("DELETE FROM member_role_mapping WHERE role_id = ?", id);
            jdbc.update("DELETE FROM role_permissions WHERE role_id = ?", id);
            jdbc.update("DELETE FROM roles WHERE id = ?", id);
        });
        for (var school : schools) {
            jdbc.update("DELETE FROM membership_group_mapping WHERE group_id IN (SELECT id FROM school_groups WHERE organization_id = ?)", school.id());
            jdbc.update("DELETE FROM school_groups WHERE organization_id = ?", school.id());
        }
    }
}
