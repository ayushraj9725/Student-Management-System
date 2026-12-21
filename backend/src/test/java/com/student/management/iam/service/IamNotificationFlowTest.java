package com.student.management.iam.service;

import com.student.management.communication.outbox.OutboxProcessorService;
import com.student.management.communication.outbox.SchoolFixture;
import com.student.management.iam.api.EmailSendOutcome;
import com.student.management.iam.enums.MembershipStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * The whole path with real services and database: an IAM change commits, the engine runs, and the
 * affected person finds the notification in their inbox (and an email only if the school is entitled).
 */
@SpringBootTest
@ActiveProfiles("h2")
class IamNotificationFlowTest {
    @Autowired private RbacService rbac;
    @Autowired private OutboxProcessorService processor;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager manager;
    @MockitoBean private EmailNotificationService email;
    private SchoolFixture fixture;
    private TransactionTemplate tx;
    private Long roleId;

    @BeforeEach
    void setUp(@Autowired EntityManager em) {
        fixture = new SchoolFixture(em, jdbc, manager);
        tx = new TransactionTemplate(manager);
        when(email.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.SENT);
    }

    @AfterEach
    void cleanUp() {
        if (roleId != null) {
            jdbc.update("DELETE FROM member_role_mapping WHERE role_id = ?", roleId);
            jdbc.update("DELETE FROM roles WHERE id = ?", roleId);
        }
        fixture.cleanup();
    }

    private Long membership(Long userId, Long orgId) {
        return jdbc.queryForObject("SELECT id FROM memberships WHERE user_id = ? AND organization_id = ?", Long.class, userId, orgId);
    }

    private void role(Long orgId) {
        String name = "Coordinator" + System.nanoTime();
        jdbc.update("INSERT INTO roles (organization_id, name, created_at) VALUES (?, ?, CURRENT_TIMESTAMP)", orgId, name);
        roleId = jdbc.queryForObject("SELECT id FROM roles WHERE organization_id = ? AND name = ?", Long.class, orgId, name);
    }

    private long inbox(Long orgId, Long userId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ? AND recipient_user_id = ?",
                Long.class, orgId, userId);
    }

    @Test
    void roleAssignmentReachesOnlyThatPersonByBellAndEmail() {
        var school = fixture.school(true, 3, false, false);
        Long person = school.activeWithEmail().get(0);
        role(school.id());
        rbac.assignRolesToMember(school.id(), membership(person, school.id()), List.of(roleId));
        assertEquals(2, processor.runDueJobsInline(), "one delivery job and one email job");
        assertEquals(1, inbox(school.id(), person));
        assertEquals(0, inbox(school.id(), school.activeWithEmail().get(1)), "colleagues are not told");
        assertTrue(jdbc.queryForObject("SELECT message FROM comm_user_notifications WHERE recipient_user_id = ?", String.class, person)
                .contains("Coordinator"));
        String address = jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, person);
        var subject = ArgumentCaptor.forClass(String.class);
        verify(email, times(1)).sendEmail(eq(address), subject.capture(), anyString(), anyString());
        assertTrue(subject.getValue().startsWith("[School " + school.slug() + "]"));
    }

    @Test
    void schoolWithoutCommunicationStillGetsTheBellButNoEmail() {
        var school = fixture.school(false, 2, false, false);
        Long person = school.activeWithEmail().get(0);
        role(school.id());
        rbac.assignRolesToMember(school.id(), membership(person, school.id()), List.of(roleId));
        processor.runDueJobsInline();
        assertEquals(1, inbox(school.id(), person));
        verifyNoInteractions(email);
    }

    @Test
    void rolledBackAccessChangeSendsNothingAndRepeatingItSendsNothingNew() {
        var school = fixture.school(true, 2, false, false);
        Long person = school.activeWithEmail().get(0);
        role(school.id());
        tx.executeWithoutResult(s -> {
            rbac.assignRolesToMember(school.id(), membership(person, school.id()), List.of(roleId));
            s.setRollbackOnly();
        });
        assertEquals(0, processor.runDueJobsInline());
        rbac.assignRolesToMember(school.id(), membership(person, school.id()), List.of(roleId));
        rbac.assignRolesToMember(school.id(), membership(person, school.id()), List.of(roleId));
        processor.runDueJobsInline();
        assertEquals(1, inbox(school.id(), person), "only the first real assignment notifies");
    }

    @Test
    void reactivationNotifiesButSuspensionDoesNot() {
        var school = fixture.school(true, 2, false, true);
        Long suspended = school.suspended();
        Long membershipId = membership(suspended, school.id());
        rbac.updateMembershipStatus(school.id(), membershipId, com.student.management.iam.dto.request.UpdateMembershipStatusRequest
                .builder().status(MembershipStatus.ACTIVE).build());
        processor.runDueJobsInline();
        assertEquals(1, inbox(school.id(), suspended));
        assertTrue(jdbc.queryForObject("SELECT message FROM comm_user_notifications WHERE recipient_user_id = ?", String.class, suspended)
                .contains("reactivated"));
        rbac.updateMembershipStatus(school.id(), membershipId, com.student.management.iam.dto.request.UpdateMembershipStatusRequest
                .builder().status(MembershipStatus.SUSPENDED).build());
        assertEquals(0, processor.runDueJobsInline());
        assertEquals(1, inbox(school.id(), suspended));
    }
}
