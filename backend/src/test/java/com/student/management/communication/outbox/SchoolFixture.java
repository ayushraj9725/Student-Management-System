package com.student.management.communication.outbox;

import com.student.management.iam.entity.Membership;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.user.entity.User;
import com.student.management.platform.entity.Organization;
import com.student.management.platform.entity.SubscriptionPlan;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Seeds committed schools for engine tests (the engine uses its own short transactions, so test-managed
 * rollbacks cannot be used) and removes everything it created.
 */
public final class SchoolFixture {
    public record School(Long id, String slug, List<Long> activeWithEmail, Long activeWithoutEmail,
                         Long suspended, List<Long> userIds) {}

    private final EntityManager em;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final List<Long> organizationIds = new ArrayList<>();
    private final List<Long> planIds = new ArrayList<>();
    private final List<Long> userIds = new ArrayList<>();

    public SchoolFixture(EntityManager em, JdbcTemplate jdbc, PlatformTransactionManager manager) {
        this.em = em;
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(manager);
    }

    public School school(boolean communicationEnabled, int withEmail, boolean noEmailMember, boolean suspendedMember) {
        return school(communicationEnabled ? Set.of("COMMUNICATION") : Set.of(), withEmail, noEmailMember, suspendedMember);
    }

    /** A school with these applications enabled (IAM_GOVERNANCE is always on). */
    public School school(Set<String> enabledApps, int withEmail, boolean noEmailMember, boolean suspendedMember) {
        return tx.execute(status -> {
            String tag = "s" + System.nanoTime();
            var plan = SubscriptionPlan.builder().name(tag).build();
            em.persist(plan);
            planIds.add(plan.getId());
            Set<String> apps = new HashSet<>(Set.of("IAM_GOVERNANCE"));
            apps.addAll(enabledApps);
            var org = Organization.builder().slug(tag).name("School " + tag).planId(plan.getId())
                    .contactEmail(tag + "@school.example").enabledApplications(apps).build();
            em.persist(org);
            organizationIds.add(org.getId());
            List<Long> ids = new ArrayList<>();
            for (int i = 0; i < withEmail; i++) {
                ids.add(member(org.getId(), tag + "u" + i, tag + "u" + i + "@school.example", MembershipStatus.ACTIVE));
            }
            Long none = noEmailMember ? member(org.getId(), tag + "n", null, MembershipStatus.ACTIVE) : null;
            Long susp = suspendedMember ? member(org.getId(), tag + "x", tag + "x@school.example",
                    MembershipStatus.SUSPENDED) : null;
            List<Long> all = new ArrayList<>(ids);
            if (none != null) all.add(none);
            if (susp != null) all.add(susp);
            return new School(org.getId(), tag, ids, none, susp, all);
        });
    }

    private Long member(Long organizationId, String name, String email, MembershipStatus status) {
        var user = User.builder().username(name).email(email).password("unused-password")
                .fullName("Person " + name).build();
        em.persist(user);
        userIds.add(user.getId());
        em.persist(new Membership(user.getId(), organizationId, status));
        return user.getId();
    }

    public void cleanup() {
        for (Long org : organizationIds) {
            for (String table : List.of("comm_outbox_jobs", "comm_user_notifications", "comm_delivery_logs",
                    "comm_announcements", "comm_tenant_settings", "comm_event_channel_rules",
                    "sd_change_log", "sd_completion", "sd_pickup_person", "sd_personal", "sd_access_log", "sd_document_file",
                    "sd_student_document", "sd_document_type", "sd_document_policy",
                    "sd_custom_field_value", "sd_custom_field", "sd_lookup_value",
                    "sd_duplicate_override", "sd_student_status_history", "sd_parent", "sd_address",
                    "sd_emergency_contact", "sd_previous_institution", "sd_health_measurement", "sd_health", "sd_student", "sd_standard",
                    "memberships")) {
                jdbc.update("DELETE FROM " + table + " WHERE organization_id = ?", org);
            }
            jdbc.update("DELETE FROM organization_enabled_applications WHERE organization_id = ?", org);
            jdbc.update("DELETE FROM organizations WHERE id = ?", org);
        }
        userIds.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
        planIds.forEach(id -> jdbc.update("DELETE FROM subscription_plans WHERE id = ?", id));
    }
}
