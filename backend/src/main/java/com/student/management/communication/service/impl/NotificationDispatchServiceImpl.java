package com.student.management.communication.service.impl;

import com.student.management.communication.api.NotificationDispatchPort;
import com.student.management.communication.api.NotificationRequest;
import com.student.management.communication.service.EventEnqueueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * The only entry point other modules use. It never throws for delivery problems: a notification
 * failure must not undo the business change that triggered it. Failures are logged at ERROR.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDispatchServiceImpl implements NotificationDispatchPort {
    private final EventEnqueueService enqueuer;

    @Override
    public void dispatch(NotificationRequest request) {
        if (request == null) {
            log.error("operation=dispatch outcome=rejected reason=null_request");
            return;
        }
        try {
            enqueuer.enqueue(request);
            log.debug("operation=dispatch outcome=queued eventCode={} organizationId={}",
                    request.eventCode(), request.organizationId());
        } catch (RuntimeException ex) {
            log.error("operation=dispatch outcome=failed eventCode={} organizationId={} exception={}",
                    request.eventCode(), request.organizationId(), ex.getClass().getSimpleName());
        }
    }
}
