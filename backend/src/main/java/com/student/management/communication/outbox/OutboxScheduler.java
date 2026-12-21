package com.student.management.communication.outbox;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Starts the outbox engine. Switch off with {@code communication.outbox.enabled=false} (the test profile does).
 * Two triggers: a fast path right after a job's transaction commits, and a polling safety net that also
 * recovers jobs left PROCESSING by a crashed instance.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "communication.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxScheduler {
    private final OutboxProcessorService processor;
    private final ThreadPoolTaskExecutor executor;

    public OutboxScheduler(OutboxProcessorService processor,
                           @Qualifier("communicationTaskExecutor") ThreadPoolTaskExecutor executor) {
        this.processor = processor;
        this.executor = executor;
    }

    @Scheduled(fixedDelayString = "${communication.outbox.poll-interval-ms:60000}",
            initialDelayString = "${communication.outbox.initial-delay-ms:10000}")
    public void poll() {
        try {
            processor.recoverStaleJobs();
            processor.pollOnce();
        } catch (RuntimeException ex) {
            log.error("operation=outbox_poll outcome=failed exception={}", ex.getClass().getSimpleName());
        }
    }

    @Scheduled(cron = "${communication.outbox.cleanup-cron:0 30 2 * * *}")
    public void cleanup() {
        try {
            processor.cleanup();
        } catch (RuntimeException ex) {
            log.error("operation=outbox_cleanup outcome=failed exception={}", ex.getClass().getSimpleName());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onJobEnqueued(OutboxJobEnqueued event) {
        try {
            executor.execute(this::poll);
        } catch (TaskRejectedException ex) {
            log.debug("operation=outbox_wakeup outcome=skipped reason=executor_full");
        }
    }
}
