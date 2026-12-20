package com.student.management.communication.repository;

import com.student.management.communication.entity.OutboxJob;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OutboxJobRepository extends Repository<OutboxJob, Long> {
    OutboxJob save(OutboxJob job);

    /**
     * System-wide poll (intentionally spans schools). At most {@code perTenantCap} due jobs per school,
     * oldest first, so one busy school cannot fill the whole batch. Rows are not locked here.
     */
    @Query(value = """
            SELECT ranked.id
            FROM (
                SELECT j.id AS id, j.next_retry_at AS next_retry_at,
                       ROW_NUMBER() OVER (PARTITION BY j.organization_id ORDER BY j.next_retry_at, j.id) AS rn
                FROM comm_outbox_jobs j
                WHERE j.status = 'PENDING'
                  AND j.next_retry_at <= :now
            ) ranked
            WHERE ranked.rn <= :perTenantCap
            ORDER BY ranked.next_retry_at, ranked.id
            LIMIT :batchSize
            """, nativeQuery = true)
    List<Long> findFairCandidateIds(@Param("now") ZonedDateTime now, @Param("perTenantCap") int perTenantCap,
                                    @Param("batchSize") int batchSize);

    /**
     * Locks the chosen rows with FOR UPDATE SKIP LOCKED: a row another instance is already claiming
     * is silently skipped, so two instances never take the same job and never wait for each other.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("""
            SELECT j
            FROM OutboxJob j
            WHERE j.id IN :ids
              AND j.status = :status
              AND j.nextRetryAt <= :now
            ORDER BY j.nextRetryAt ASC, j.id ASC
            """)
    List<OutboxJob> lockPending(@Param("ids") Collection<Long> ids, @Param("status") OutboxJob.Status status,
                                @Param("now") ZonedDateTime now);

    @Query("""
            SELECT j
            FROM OutboxJob j
            WHERE j.id = :id
            """)
    Optional<OutboxJob> findJobById(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE OutboxJob j
            SET j.status = :pending, j.lockedAt = NULL, j.lockedBy = NULL,
                j.nextRetryAt = :now, j.updatedAt = :now
            WHERE j.status = :processing
              AND j.lockedAt < :staleBefore
              AND j.attemptCount < j.maxAttempts
            """)
    int requeueStale(@Param("pending") OutboxJob.Status pending, @Param("processing") OutboxJob.Status processing,
                     @Param("staleBefore") ZonedDateTime staleBefore, @Param("now") ZonedDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE OutboxJob j
            SET j.status = :dead, j.lockedAt = NULL, j.lockedBy = NULL,
                j.lastError = :error, j.updatedAt = :now
            WHERE j.status = :processing
              AND j.lockedAt < :staleBefore
              AND j.attemptCount >= j.maxAttempts
            """)
    int deadLetterStale(@Param("dead") OutboxJob.Status dead, @Param("processing") OutboxJob.Status processing,
                        @Param("staleBefore") ZonedDateTime staleBefore, @Param("now") ZonedDateTime now,
                        @Param("error") String error);

    @Query("""
            SELECT j.id
            FROM OutboxJob j
            WHERE j.status = :status
              AND j.updatedAt < :before
            ORDER BY j.updatedAt ASC
            """)
    List<Long> findFinishedIds(@Param("status") OutboxJob.Status status,
                               @Param("before") ZonedDateTime before, Pageable pageable);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM OutboxJob j
            WHERE j.id IN :ids
            """)
    int deleteByIds(@Param("ids") List<Long> ids);

    @Query("""
            SELECT j
            FROM OutboxJob j
            WHERE j.organizationId = :organizationId
              AND j.id = :id
            """)
    Optional<OutboxJob> findJob(@Param("id") Long id, @Param("organizationId") Long organizationId);

    @Query("""
            SELECT j
            FROM OutboxJob j
            WHERE j.organizationId = :organizationId
              AND j.idempotencyKey = :idempotencyKey
            """)
    Optional<OutboxJob> findJobForKey(@Param("organizationId") Long organizationId,
                                      @Param("idempotencyKey") String idempotencyKey);
}
