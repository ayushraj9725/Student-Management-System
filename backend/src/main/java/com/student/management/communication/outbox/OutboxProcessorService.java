package com.student.management.communication.outbox;

import com.student.management.communication.entity.Announcement;
import com.student.management.communication.entity.OutboxJob;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.communication.outbox.payload.SourceRef;
import com.student.management.communication.entity.DeliveryLog;
import com.student.management.communication.repository.AnnouncementRepository;
import com.student.management.communication.repository.DeliveryLogRepository;
import com.student.management.communication.repository.UserNotificationRepository;
import com.student.management.shared.context.TenantContext;
import com.student.management.shared.context.TenantContextHolder;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.net.InetAddress;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Claims due jobs and runs them on the bounded communication executor. Every job runs with its own
 * school context and request ID, and always cleans both up, so work from one school can never leak into another.
 */
@Slf4j
@Service
public class OutboxProcessorService {
    private final OutboxJobStateService state;
    private final List<OutboxJobHandler> handlers;
    private final ThreadPoolTaskExecutor executor;
    private final AnnouncementRepository announcements;
    private final UserNotificationRepository notifications;
    private final DeliveryLogRepository deliveryLogs;
    private final ObjectMapper mapper;
    private final TransactionTemplate tx;
    private final String workerId;

    public OutboxProcessorService(OutboxJobStateService state, List<OutboxJobHandler> handlers,
                                  @Qualifier("communicationTaskExecutor") ThreadPoolTaskExecutor executor,
                                  AnnouncementRepository announcements, UserNotificationRepository notifications,
                                  DeliveryLogRepository deliveryLogs,
                                  ObjectMapper mapper, PlatformTransactionManager transactionManager) {
        this.state = state;
        this.handlers = handlers;
        this.executor = executor;
        this.announcements = announcements;
        this.notifications = notifications;
        this.deliveryLogs = deliveryLogs;
        this.mapper = mapper;
        this.tx = new TransactionTemplate(transactionManager);
        this.workerId = host() + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Claims due jobs (up to the executor's free queue space) and hands them to the pool. Returns how many. */
    public int pollOnce() {
        int free = executor.getThreadPoolExecutor().getQueue().remainingCapacity();
        if (free <= 0) return 0;
        List<ClaimedJob> claimed = state.claim(workerId, Math.min(OutboxPolicy.BATCH_SIZE, free),
                OutboxPolicy.PER_TENANT_CAP, OutboxJobStateService.now());
        for (ClaimedJob job : claimed) {
            try {
                executor.execute(() -> execute(job));
            } catch (TaskRejectedException ex) {
                state.release(job.id(), OutboxJobStateService.now());
                log.warn("operation=outbox_poll outcome=executor_full jobId={}", job.id());
            }
        }
        return claimed.size();
    }

    /** Claims and runs due jobs on the calling thread until none are left (tests and maintenance). */
    public int runDueJobsInline() {
        int total = 0;
        List<ClaimedJob> claimed;
        do {
            claimed = state.claim(workerId, OutboxPolicy.BATCH_SIZE, OutboxPolicy.PER_TENANT_CAP,
                    OutboxJobStateService.now());
            claimed.forEach(this::execute);
            total += claimed.size();
        } while (!claimed.isEmpty());
        return total;
    }

    void execute(ClaimedJob job) {
        long started = System.nanoTime();
        MDC.put("requestId", "outbox-" + job.id());
        MDC.put("organizationId", String.valueOf(job.organizationId()));
        TenantContextHolder.setContext(new TenantContext(null, job.organizationId(), null, null,
                "SYSTEM", false, false, false));
        try {
            handlers.stream().filter(h -> h.handles(job.type())).findFirst()
                    .orElseThrow(() -> new IllegalStateException("NO_HANDLER_FOR_" + job.type()))
                    .handle(job);
            state.complete(job.id());
            log.debug("operation=outbox_job outcome=completed jobId={} type={} organizationId={} attempt={} durationMs={}",
                    job.id(), job.type(), job.organizationId(), job.attempt(), (System.nanoTime() - started) / 1_000_000);
        } catch (Exception ex) {
            recordFailure(job, ex);
        } finally {
            TenantContextHolder.clear();
            MDC.remove("requestId");
            MDC.remove("organizationId");
        }
    }

    private void recordFailure(ClaimedJob job, Exception ex) {
        String code = ex.getClass().getSimpleName() + (ex instanceof IllegalStateException && ex.getMessage() != null
                && ex.getMessage().matches("[A-Z_]{3,60}") ? ":" + ex.getMessage() : "");
        try {
            OutboxJobStateService.Failure failure = state.fail(job.id(), code, OutboxJobStateService.now());
            if (failure.deadLetter()) {
                log.error("operation=outbox_job outcome=dead_letter jobId={} type={} organizationId={} attempts={} error={}",
                        job.id(), job.type(), job.organizationId(), job.attempt(), code);
                markAnnouncementFailed(job);
            } else {
                log.warn("operation=outbox_job outcome=retry_scheduled jobId={} type={} organizationId={} attempt={} retryAt={} error={}",
                        job.id(), job.type(), job.organizationId(), job.attempt(), failure.retryAt(), code);
            }
        } catch (RuntimeException stateFailure) {
            log.error("operation=outbox_job outcome=state_update_failed jobId={} exception={}",
                    job.id(), stateFailure.getClass().getSimpleName());
        }
    }

    private void markAnnouncementFailed(ClaimedJob job) {
        try {
            SourceRef ref = mapper.readValue(job.payloadJson(), SourceRef.class);
            if (ref.sourceType() == NotificationSourceType.ANNOUNCEMENT && ref.sourceId() != null) {
                tx.executeWithoutResult(s -> announcements.updateStatus(ref.sourceId(), job.organizationId(),
                        Announcement.Status.PARTIAL_FAILURE, OutboxJobStateService.now()));
            }
        } catch (RuntimeException ex) {
            log.error("operation=outbox_job outcome=announcement_status_failed jobId={} exception={}",
                    job.id(), ex.getClass().getSimpleName());
        }
    }

    public int recoverStaleJobs() {
        int[] result = state.recoverStale(OutboxJobStateService.now());
        if (result[0] + result[1] > 0) {
            log.warn("operation=outbox_recover requeued={} deadLettered={}", result[0], result[1]);
        }
        return result[0] + result[1];
    }

    /** Nightly retention: completed jobs after 7 days, read in-app notifications after 180 days. */
    public int[] cleanup() {
        ZonedDateTime now = OutboxJobStateService.now();
        int jobs = 0;
        int removed;
        do {
            removed = state.deleteCompletedOlderThan(now.minus(OutboxPolicy.KEEP_COMPLETED_JOBS));
            jobs += removed;
        } while (removed >= OutboxPolicy.CLEANUP_BATCH);
        int inbox = 0;
        do {
            removed = tx.execute(s -> {
                List<Long> ids = notifications.findReadIdsOlderThan(now.minus(OutboxPolicy.KEEP_READ_NOTIFICATIONS),
                        PageRequest.of(0, OutboxPolicy.CLEANUP_BATCH));
                return ids.isEmpty() ? 0 : notifications.deleteByIds(ids);
            });
            inbox += removed;
        } while (removed >= OutboxPolicy.CLEANUP_BATCH);
        int logsDeleted = 0;
        do {
            removed = tx.execute(s -> {
                List<Long> ids = deliveryLogs.findFinishedIdsOlderThan(now.minus(OutboxPolicy.KEEP_DELIVERY_LOGS),
                        DeliveryLog.Status.QUEUED, PageRequest.of(0, OutboxPolicy.CLEANUP_BATCH));
                return ids.isEmpty() ? 0 : deliveryLogs.deleteByIds(ids);
            });
            logsDeleted += removed;
        } while (removed >= OutboxPolicy.CLEANUP_BATCH);
        log.info("operation=outbox_cleanup completedJobsDeleted={} readNotificationsDeleted={} deliveryLogsDeleted={}",
                jobs, inbox, logsDeleted);
        return new int[]{jobs, inbox, logsDeleted};
    }

    private static String host() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception ex) {
            return "instance";
        }
    }
}
