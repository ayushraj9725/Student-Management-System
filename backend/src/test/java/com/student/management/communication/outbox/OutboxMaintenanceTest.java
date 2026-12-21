package com.student.management.communication.outbox;

import com.student.management.communication.entity.OutboxJob;
import com.student.management.communication.repository.OutboxJobRepository;
import com.student.management.shared.context.TenantContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("h2")
class OutboxMaintenanceTest {
    private static final long ORG_A = 900_001L;
    private static final long ORG_B = 900_002L;
    @Autowired private OutboxJobStateService state;
    @Autowired private OutboxProcessorService processor;
    @Autowired private OutboxJobRepository jobs;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager manager;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM comm_outbox_jobs WHERE organization_id IN (?, ?)", ORG_A, ORG_B);
        jdbc.update("DELETE FROM comm_user_notifications WHERE organization_id IN (?, ?)", ORG_A, ORG_B);
        jdbc.update("DELETE FROM comm_delivery_logs WHERE organization_id IN (?, ?)", ORG_A, ORG_B);
    }

    private List<Long> seed(long org, int count, OutboxJob.Status status) {
        return new TransactionTemplate(manager).execute(s -> {
            List<Long> ids = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                ids.add(jobs.save(OutboxJob.builder().organizationId(org).jobType(OutboxJob.Type.DISPATCH_EXTERNAL)
                        .idempotencyKey("k" + System.nanoTime() + "-" + i).payloadJson("{}").status(status)
                        .nextRetryAt(OutboxJobStateService.now().minusMinutes(1)).build()).getId());
            }
            return ids;
        });
    }

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    @Test
    void oneBusySchoolCannotFillTheWholeBatch() {
        seed(ORG_A, 30, OutboxJob.Status.PENDING);
        seed(ORG_B, 5, OutboxJob.Status.PENDING);
        var first = state.claim("w1", 50, 20, OutboxJobStateService.now());
        assertEquals(20, first.stream().filter(j -> j.organizationId() == ORG_A).count());
        assertEquals(5, first.stream().filter(j -> j.organizationId() == ORG_B).count());
        assertTrue(first.stream().allMatch(j -> j.attempt() == 1));
        assertEquals(25, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE status = 'PROCESSING' AND locked_by = 'w1'"));
        assertEquals(10, state.claim("w1", 50, 20, OutboxJobStateService.now()).size());
        assertTrue(state.claim("w1", 50, 20, OutboxJobStateService.now()).isEmpty());
    }

    @Test
    void jobsNotYetDueOrAlreadyClaimedAreIgnored() {
        seed(ORG_A, 2, OutboxJob.Status.PENDING);
        seed(ORG_A, 2, OutboxJob.Status.PROCESSING);
        seed(ORG_A, 2, OutboxJob.Status.DEAD_LETTER);
        jdbc.update("UPDATE comm_outbox_jobs SET next_retry_at = DATEADD('HOUR', 1, CURRENT_TIMESTAMP) WHERE organization_id = ? AND status = 'PENDING' AND id = (SELECT MIN(id) FROM comm_outbox_jobs WHERE organization_id = ? AND status = 'PENDING')", ORG_A, ORG_A);
        assertEquals(1, state.claim("w1", 50, 20, OutboxJobStateService.now()).size());
    }

    @Test
    void twoInstancesClaimingTogetherNeverShareAJob() throws Exception {
        for (int i = 0; i < 6; i++) seed(ORG_A + 100 + i, 10, OutboxJob.Status.PENDING);
        var barrier = new CyclicBarrier(2);
        Set<Long> all = new HashSet<>();
        int claims = 0;
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < 4; round++) {
                var a = pool.submit(() -> { barrier.await(10, TimeUnit.SECONDS); return state.claim("a", 15, 20, OutboxJobStateService.now()); });
                var b = pool.submit(() -> { barrier.await(10, TimeUnit.SECONDS); return state.claim("b", 15, 20, OutboxJobStateService.now()); });
                for (var job : concat(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS))) {
                    assertTrue(all.add(job.id()), "job " + job.id() + " was claimed twice");
                    claims++;
                }
            }
        } finally {
            jdbc.update("DELETE FROM comm_outbox_jobs WHERE organization_id BETWEEN ? AND ?", ORG_A + 100, ORG_A + 105);
        }
        assertEquals(60, claims);
    }

    private List<ClaimedJob> concat(List<ClaimedJob> a, List<ClaimedJob> b) {
        return java.util.stream.Stream.concat(a.stream(), b.stream()).collect(Collectors.toList());
    }

    @Test
    void jobsLockedByACrashedInstanceAreRecovered() {
        List<Long> fresh = seed(ORG_A, 1, OutboxJob.Status.PROCESSING);
        List<Long> retryable = seed(ORG_A, 1, OutboxJob.Status.PROCESSING);
        List<Long> exhausted = seed(ORG_A, 1, OutboxJob.Status.PROCESSING);
        jdbc.update("UPDATE comm_outbox_jobs SET locked_at = DATEADD('MINUTE', -1, CURRENT_TIMESTAMP), attempt_count = 1 WHERE id = ?", fresh.getFirst());
        jdbc.update("UPDATE comm_outbox_jobs SET locked_at = DATEADD('MINUTE', -10, CURRENT_TIMESTAMP), attempt_count = 1 WHERE id = ?", retryable.getFirst());
        jdbc.update("UPDATE comm_outbox_jobs SET locked_at = DATEADD('MINUTE', -10, CURRENT_TIMESTAMP), attempt_count = 3 WHERE id = ?", exhausted.getFirst());
        assertEquals(2, processor.recoverStaleJobs());
        assertEquals("PROCESSING", jdbc.queryForObject("SELECT status FROM comm_outbox_jobs WHERE id = ?", String.class, fresh.getFirst()));
        assertEquals("PENDING", jdbc.queryForObject("SELECT status FROM comm_outbox_jobs WHERE id = ?", String.class, retryable.getFirst()));
        assertEquals("DEAD_LETTER", jdbc.queryForObject("SELECT status FROM comm_outbox_jobs WHERE id = ?", String.class, exhausted.getFirst()));
        assertEquals(0, processor.recoverStaleJobs());
    }

    @Test
    void aLongRunningJobThatKeepsCheckpointingIsNotRecoveredAsCrashed() {
        List<Long> ids = seed(ORG_A, 1, OutboxJob.Status.PROCESSING);
        jdbc.update("UPDATE comm_outbox_jobs SET locked_at = DATEADD('MINUTE', -10, CURRENT_TIMESTAMP), attempt_count = 1 WHERE id = ?", ids.getFirst());
        state.saveCheckpoint(ids.getFirst(), "{}");
        assertEquals(0, processor.recoverStaleJobs());
        assertEquals("PROCESSING", jdbc.queryForObject("SELECT status FROM comm_outbox_jobs WHERE id = ?", String.class, ids.getFirst()));
    }

    @Test
    void failedJobLeavesNoSchoolContextOrRequestIdOnTheWorkerThread() {
        List<Long> ids = seed(ORG_A, 1, OutboxJob.Status.PENDING);
        jdbc.update("UPDATE comm_outbox_jobs SET payload_json = '{broken' WHERE id = ?", ids.getFirst());
        var claimed = state.claim("w1", 10, 20, OutboxJobStateService.now());
        assertEquals(1, claimed.size());
        processor.execute(claimed.getFirst());
        assertNull(TenantContextHolder.getContext());
        assertNull(MDC.get("requestId"));
        assertNull(MDC.get("organizationId"));
        assertEquals("PENDING", jdbc.queryForObject("SELECT status FROM comm_outbox_jobs WHERE id = ?", String.class, ids.getFirst()));
        assertNull(jdbc.queryForObject("SELECT locked_by FROM comm_outbox_jobs WHERE id = ?", String.class, ids.getFirst()));
    }

    @Test
    void retentionRemovesOnlyOldCompletedJobsAndOldReadNotifications() {
        OffsetDateTime old = OffsetDateTime.now(ZoneOffset.UTC).minusDays(8);
        List<Long> oldDone = seed(ORG_A, 1, OutboxJob.Status.COMPLETED);
        List<Long> freshDone = seed(ORG_A, 1, OutboxJob.Status.COMPLETED);
        List<Long> oldPending = seed(ORG_A, 1, OutboxJob.Status.PENDING);
        jdbc.update("UPDATE comm_outbox_jobs SET updated_at = ? WHERE id IN (?, ?)", old, oldDone.getFirst(), oldPending.getFirst());
        notification("old-read", true, 200);
        notification("recent-read", true, 10);
        notification("old-unread", false, 200);
        log("SENT", 200);
        log("FAILED", 200);
        log("QUEUED", 200);
        log("SENT", 10);
        int[] removed = processor.cleanup();
        assertEquals(1, removed[0]);
        assertEquals(1, removed[1]);
        assertEquals(2, removed[2], "old finished logs go; old queued and recent logs stay");
        assertEquals(2, count("SELECT COUNT(*) FROM comm_delivery_logs WHERE organization_id = ?", ORG_A));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE id = ?", oldDone.getFirst()));
        assertEquals(1, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE id = ?", freshDone.getFirst()));
        assertEquals(1, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE id = ?", oldPending.getFirst()));
        assertEquals(2, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", ORG_A));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_user_notifications WHERE title = 'old-read'"));
    }

    private void log(String status, int daysOld) {
        jdbc.update("INSERT INTO comm_delivery_logs (organization_id, source_type, recipient_address, channel, status,"
                + " attempt_count, created_at) VALUES (?, 'SYSTEM_EVENT', 'a@b.example', 'EMAIL', ?, 1, ?)",
                ORG_A, status, OffsetDateTime.now(ZoneOffset.UTC).minusDays(daysOld));
    }

    private void notification(String title, boolean read, int daysOld) {
        jdbc.update("INSERT INTO comm_user_notifications (organization_id, recipient_user_id, source_type, title, message,"
                + " category, priority, is_read, created_at) VALUES (?, 1, 'SYSTEM_EVENT', ?, 'm', 'IAM', 'NORMAL', ?, ?)",
                ORG_A, title, read, OffsetDateTime.now(ZoneOffset.UTC).minusDays(daysOld));
    }
}
