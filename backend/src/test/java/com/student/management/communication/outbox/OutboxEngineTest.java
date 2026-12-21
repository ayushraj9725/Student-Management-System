package com.student.management.communication.outbox;

import ch.qos.logback.classic.Level;
import com.student.management.communication.api.*;
import com.student.management.iam.api.EmailSendOutcome;
import com.student.management.iam.service.EmailNotificationService;
import com.student.management.shared.LogCapture;
import com.student.management.communication.api.AudienceTargetType;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("h2")
class OutboxEngineTest {
    @Autowired private NotificationDispatchPort dispatch;
    @Autowired private OutboxProcessorService processor;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager manager;
    @MockitoBean private EmailNotificationService email;
    private SchoolFixture fixture;
    private TransactionTemplate tx;

    @BeforeEach
    void setUp(@Autowired EntityManager em) {
        fixture = new SchoolFixture(em, jdbc, manager);
        tx = new TransactionTemplate(manager);
        when(email.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.SENT);
    }

    @AfterEach
    void cleanUp() {
        fixture.cleanup();
    }

    private NotificationRequest request(Long org, String key) {
        return NotificationRequest.builder().organizationId(org).eventCode("IAM_ROLE_ASSIGNED")
                .audience(AudienceSpec.allTenantUsers()).category(NotificationCategory.IAM)
                .priority(NotificationPriority.IMPORTANT).title("New role").message("Role assigned <b>now</b>")
                .actionUrl("/dashboard").idempotencyKey(key).syncExternal(true).build();
    }

    private void send(Long org, String key) {
        tx.executeWithoutResult(s -> dispatch.dispatch(request(org, key)));
    }

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    private void makeRetryDue() {
        jdbc.update("UPDATE comm_outbox_jobs SET next_retry_at = DATEADD('MINUTE', -1, CURRENT_TIMESTAMP) WHERE status = 'PENDING'");
    }

    @Test
    void eventReachesOnlyActiveMembersAcrossChunksWithEmailAndIsolation() {
        var school = fixture.school(true, 204, true, true);
        var other = fixture.school(true, 3, false, false);
        try (var logs = new LogCapture(com.student.management.communication.outbox.FanoutJobHandler.class)) {
            send(school.id(), "role-1");
            assertEquals(3, processor.runDueJobsInline(), "one fan-out job and two external chunk jobs");
            assertTrue(logs.messages(Level.INFO).getFirst().contains("recipients=205"));
        }
        assertEquals(205, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", school.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", other.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ? AND recipient_user_id = ?",
                school.id(), school.suspended()));
        assertEquals(1, count("SELECT COUNT(DISTINCT message) FROM comm_user_notifications WHERE organization_id = ?", school.id()));
        assertEquals(204, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE organization_id = ? AND status = 'SENT'", school.id()));
        assertEquals(1, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE organization_id = ? AND status = 'SKIPPED'"
                + " AND error_message = 'NO_VALID_EMAIL'", school.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE organization_id = ? AND status <> 'COMPLETED'", school.id()));
        assertEquals(3, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE organization_id = ?", school.id()));
        var subject = ArgumentCaptor.forClass(String.class);
        var html = ArgumentCaptor.forClass(String.class);
        verify(email, times(204)).sendEmail(anyString(), subject.capture(), anyString(), html.capture());
        assertTrue(subject.getValue().startsWith("[" + "School " + school.slug() + "]"));
        assertTrue(html.getValue().contains("&lt;b&gt;now&lt;/b&gt;"));
        verifyNoMoreInteractions(email);
    }

    @Test
    void duplicateDispatchCreatesOneJobAndOneNotificationPerPerson() {
        var school = fixture.school(true, 3, false, false);
        send(school.id(), "same-key");
        send(school.id(), "same-key");
        send(school.id(), "other-key");
        assertEquals(2, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE job_type = 'FANOUT_EVENT' AND organization_id = ?", school.id()));
        processor.runDueJobsInline();
        assertEquals(6, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", school.id()));
        assertEquals(6, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE organization_id = ?", school.id()));
    }

    @Test
    void interruptedFanoutResumesAfterItsCheckpointWithoutDuplicates(@Autowired OutboxService outbox,
                                                                      @Autowired tools.jackson.databind.ObjectMapper mapper) {
        var school = fixture.school(true, 4, false, false);
        Long checkpoint = school.activeWithEmail().get(1);
        var payload = new com.student.management.communication.outbox.payload.FanoutPayload(
                com.student.management.communication.enums.NotificationSourceType.SYSTEM_EVENT, null,
                "IAM_ROLE_ASSIGNED", "IAM_ROLE_ASSIGNED", NotificationCategory.IAM, NotificationPriority.NORMAL,
                "Title", "Body", null, AudienceTargetType.ALL_TENANT_USERS, List.of(), false, null, checkpoint, 2);
        var job = tx.execute(s -> outbox.enqueue(school.id(), com.student.management.communication.entity.OutboxJob.Type.FANOUT_EVENT,
                null, "resume-1", payload));
        assertEquals(1, processor.runDueJobsInline());
        assertEquals(2, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", school.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ? AND recipient_user_id IN (?, ?)",
                school.id(), school.activeWithEmail().get(0), checkpoint), "already-processed recipients are not touched again");
        var saved = mapper.readValue(jdbc.queryForObject("SELECT payload_json FROM comm_outbox_jobs WHERE id = ?",
                String.class, job.getId()), com.student.management.communication.outbox.payload.FanoutPayload.class);
        assertEquals(school.activeWithEmail().get(3), saved.lastCursor());
        assertEquals(4, saved.processed());
    }

    @Test
    void jobExistsOnlyIfTheBusinessChangeCommitted() {
        var school = fixture.school(true, 2, false, false);
        tx.executeWithoutResult(s -> {
            dispatch.dispatch(request(school.id(), "rolled-back"));
            s.setRollbackOnly();
        });
        assertEquals(0, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE organization_id = ?", school.id()));
        send(school.id(), "committed");
        assertEquals(1, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE organization_id = ? AND status = 'PENDING'", school.id()));
    }

    @Test
    void schoolWithoutCommunicationStillGetsInAppButNoEmail() {
        var school = fixture.school(false, 3, false, false);
        send(school.id(), "role-2");
        processor.runDueJobsInline();
        assertEquals(3, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", school.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE organization_id = ?", school.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE job_type = 'DISPATCH_EXTERNAL' AND organization_id = ?", school.id()));
        verifyNoInteractions(email);
    }

    @Test
    void emailSwitchesOffBySettingOrRuleStopEmailButKeepInApp() {
        var school = fixture.school(true, 2, false, false);
        jdbc.update("INSERT INTO comm_tenant_settings (organization_id, sender_display_name, email_sync_enabled,"
                + " whatsapp_sync_enabled, sms_sync_enabled, created_at) VALUES (?, 'DPS', FALSE, FALSE, FALSE, CURRENT_TIMESTAMP)", school.id());
        send(school.id(), "role-3");
        processor.runDueJobsInline();
        assertEquals(2, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", school.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE organization_id = ?", school.id()));
        jdbc.update("UPDATE comm_tenant_settings SET email_sync_enabled = TRUE WHERE organization_id = ?", school.id());
        jdbc.update("INSERT INTO comm_event_channel_rules (organization_id, event_code, in_app_enabled, email_enabled,"
                + " whatsapp_enabled, sms_enabled, created_at) VALUES (?, 'IAM_ROLE_ASSIGNED', TRUE, FALSE, FALSE, FALSE, CURRENT_TIMESTAMP)", school.id());
        send(school.id(), "role-4");
        processor.runDueJobsInline();
        assertEquals(4, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", school.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE organization_id = ?", school.id()));
        verifyNoInteractions(email);
    }

    @Test
    void failedEmailsRetryOnlyTheFailedRecipientsThenDeadLetterAfterThreeAttempts() {
        var school = fixture.school(true, 3, false, false);
        when(email.sendEmail(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(EmailSendOutcome.FAILED, EmailSendOutcome.SENT);
        try (var logs = new LogCapture(OutboxProcessorService.class)) {
            send(school.id(), "role-5");
            processor.runDueJobsInline();
            assertEquals(2, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE status = 'SENT' AND organization_id = ?", school.id()));
            assertEquals(1, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE status = 'FAILED' AND attempt_count = 1 AND organization_id = ?", school.id()));
            assertEquals(1, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE status = 'PENDING' AND job_type = 'DISPATCH_EXTERNAL' AND organization_id = ?", school.id()));
            assertEquals(0, processor.runDueJobsInline(), "backoff keeps the retry from running immediately");
            makeRetryDue();
            processor.runDueJobsInline();
            assertEquals(3, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE status = 'SENT' AND organization_id = ?", school.id()));
            assertEquals(4, mockingDetails(email).getInvocations().size(), "only the failed recipient was retried");
            assertTrue(logs.messages(Level.WARN).stream().anyMatch(m -> m.contains("retry_scheduled")));
            assertTrue(logs.list.stream().noneMatch(e -> e.getFormattedMessage().contains("@school.example")));
        }
    }

    @Test
    void permanentFailureEndsAsDeadLetterWithVisibleFailedLogs() {
        var school = fixture.school(true, 2, false, false);
        when(email.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.FAILED);
        try (var logs = new LogCapture(OutboxProcessorService.class)) {
            send(school.id(), "role-6");
            for (int round = 0; round < 3; round++) {
                processor.runDueJobsInline();
                makeRetryDue();
            }
            assertEquals(1, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE status = 'DEAD_LETTER' AND attempt_count = 3 AND organization_id = ?", school.id()));
            assertEquals(2, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE status = 'FAILED' AND attempt_count = 3 AND error_message = 'PROVIDER_ERROR' AND organization_id = ?", school.id()));
            assertEquals(1, logs.messages(Level.ERROR).size());
            assertTrue(jdbc.queryForObject("SELECT last_error FROM comm_outbox_jobs WHERE status = 'DEAD_LETTER' AND organization_id = ?",
                    String.class, school.id()).startsWith("IllegalStateException:EMAIL_SEND_FAILED"));
        }
        assertEquals(0, processor.runDueJobsInline(), "a dead-lettered job is never picked up again");
        verify(email, times(6)).sendEmail(anyString(), anyString(), anyString(), anyString());
    }
}
