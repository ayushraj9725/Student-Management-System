package com.student.management.communication.outbox;

import com.student.management.communication.entity.OutboxJob;
import com.student.management.communication.repository.OutboxJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Short transactions that move a job through PENDING -> PROCESSING -> COMPLETED / retry / DEAD_LETTER.
 * No external I/O ever happens inside these transactions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OutboxJobStateService {
    private final OutboxJobRepository jobs;

    public record Failure(boolean deadLetter, ZonedDateTime retryAt) {}

    @Transactional
    public List<ClaimedJob> claim(String workerId, int batchSize, int perTenantCap, ZonedDateTime now) {
        List<Long> candidates = jobs.findFairCandidateIds(now, perTenantCap, batchSize);
        if (candidates.isEmpty()) return List.of();
        List<ClaimedJob> claimed = new ArrayList<>();
        for (OutboxJob job : jobs.lockPending(candidates, OutboxJob.Status.PENDING, now)) {
            job.setStatus(OutboxJob.Status.PROCESSING);
            job.setLockedAt(now);
            job.setLockedBy(workerId);
            job.setAttemptCount(job.getAttemptCount() + 1);
            claimed.add(new ClaimedJob(job.getId(), job.getOrganizationId(), job.getJobType(), job.getReferenceId(),
                    job.getPayloadJson(), job.getAttemptCount(), job.getMaxAttempts()));
        }
        return claimed;
    }

    @Transactional
    public void complete(Long jobId) {
        jobs.findJobById(jobId).ifPresent(job -> {
            job.setStatus(OutboxJob.Status.COMPLETED);
            job.setLockedAt(null);
            job.setLockedBy(null);
            job.setLastError(null);
        });
    }

    @Transactional
    public Failure fail(Long jobId, String errorCode, ZonedDateTime now) {
        OutboxJob job = jobs.findJobById(jobId).orElseThrow();
        job.setLockedAt(null);
        job.setLockedBy(null);
        job.setLastError(truncate(errorCode));
        if (job.getAttemptCount() >= job.getMaxAttempts()) {
            job.setStatus(OutboxJob.Status.DEAD_LETTER);
            return new Failure(true, null);
        }
        int index = Math.min(Math.max(job.getAttemptCount(), 1), OutboxPolicy.BACKOFF.length) - 1;
        job.setStatus(OutboxJob.Status.PENDING);
        job.setNextRetryAt(now.plus(OutboxPolicy.BACKOFF[index]));
        return new Failure(false, job.getNextRetryAt());
    }

    /** Gives a claimed job back (for example when the executor is full) without counting the attempt. */
    @Transactional
    public void release(Long jobId, ZonedDateTime now) {
        jobs.findJobById(jobId).ifPresent(job -> {
            job.setStatus(OutboxJob.Status.PENDING);
            job.setLockedAt(null);
            job.setLockedBy(null);
            job.setAttemptCount(Math.max(0, job.getAttemptCount() - 1));
            job.setNextRetryAt(now);
        });
    }

    @Transactional
    public void saveCheckpoint(Long jobId, String payloadJson) {
        // Each checkpoint also proves the worker is alive, so a long broadcast is never mistaken for a crash.
        jobs.findJobById(jobId).ifPresent(job -> {
            job.setPayloadJson(payloadJson);
            job.setLockedAt(now());
        });
    }

    /** Recovers jobs whose instance died while PROCESSING. Returns {requeued, deadLettered}. */
    @Transactional
    public int[] recoverStale(ZonedDateTime now) {
        ZonedDateTime staleBefore = now.minus(OutboxPolicy.STALE_AFTER);
        int dead = jobs.deadLetterStale(OutboxJob.Status.DEAD_LETTER, OutboxJob.Status.PROCESSING,
                staleBefore, now, "STALE_LOCK_EXHAUSTED");
        int requeued = jobs.requeueStale(OutboxJob.Status.PENDING, OutboxJob.Status.PROCESSING, staleBefore, now);
        return new int[]{requeued, dead};
    }

    @Transactional
    public int deleteCompletedOlderThan(ZonedDateTime before) {
        List<Long> ids = jobs.findFinishedIds(OutboxJob.Status.COMPLETED, before,
                PageRequest.of(0, OutboxPolicy.CLEANUP_BATCH));
        return ids.isEmpty() ? 0 : jobs.deleteByIds(ids);
    }

    /**
     * Engine clock, truncated to microseconds. Databases store microseconds and may round a nanosecond
     * value up, which would make a job look like it is due a moment in the future.
     */
    public static ZonedDateTime now() {
        return ZonedDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    }

    private String truncate(String text) {
        if (text == null) return null;
        return text.length() <= OutboxPolicy.MAX_ERROR_LENGTH ? text : text.substring(0, OutboxPolicy.MAX_ERROR_LENGTH);
    }
}
