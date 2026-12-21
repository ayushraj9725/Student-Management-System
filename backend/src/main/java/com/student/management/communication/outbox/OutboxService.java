package com.student.management.communication.outbox;

import com.student.management.communication.entity.OutboxJob;
import com.student.management.communication.repository.OutboxJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

/**
 * Writes outbox jobs inside the caller's transaction, so a job exists if and only if the business
 * change that caused it committed.
 */
@Service
@RequiredArgsConstructor
public class OutboxService {
    private final OutboxJobRepository jobs;
    private final ObjectMapper mapper;
    private final ApplicationEventPublisher events;

    public Optional<OutboxJob> findByKey(Long organizationId, String idempotencyKey) {
        return jobs.findJobForKey(organizationId, idempotencyKey);
    }

    /** Idempotent: a second call with the same school and key returns the existing job and creates nothing. */
    @Transactional
    public OutboxJob enqueue(Long organizationId, OutboxJob.Type type, Long referenceId,
                             String idempotencyKey, Object payload) {
        Optional<OutboxJob> existing = jobs.findJobForKey(organizationId, idempotencyKey);
        if (existing.isPresent()) return existing.get();
        OutboxJob job = jobs.save(OutboxJob.builder()
                .organizationId(organizationId)
                .jobType(type)
                .referenceId(referenceId)
                .idempotencyKey(idempotencyKey)
                .payloadJson(mapper.writeValueAsString(payload))
                .nextRetryAt(OutboxJobStateService.now())
                .build());
        events.publishEvent(new OutboxJobEnqueued(job.getId()));
        return job;
    }
}
