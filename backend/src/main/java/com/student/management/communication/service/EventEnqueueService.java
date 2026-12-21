package com.student.management.communication.service;

import com.student.management.communication.api.NotificationRequest;
import com.student.management.communication.entity.OutboxJob;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.communication.outbox.OutboxKeys;
import com.student.management.communication.outbox.OutboxService;
import com.student.management.communication.outbox.payload.FanoutPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Turns a system event into one outbox job. It deliberately joins the caller's transaction (it is not
 * itself transactional): the job then exists if and only if the business change committed, so a rolled-back
 * change never sends a notification and a committed change never loses one. All decisions that can fail
 * for non-database reasons are made before anything is written, and the port catches them, so only a real
 * database failure (which would abort the business write anyway) can affect the caller's transaction.
 */
@Service
@RequiredArgsConstructor
public class EventEnqueueService {
    private final ExternalDeliveryPolicy policy;
    private final OutboxService outbox;

    public void enqueue(NotificationRequest request) {
        boolean email = policy.emailAllowed(request.organizationId(), request.eventCode(), request.syncExternal());
        FanoutPayload payload = new FanoutPayload(NotificationSourceType.SYSTEM_EVENT, null, request.eventCode(),
                request.eventCode(), request.category(), request.priority(), request.title(), request.message(),
                request.actionUrl(), request.audience().targetType(), request.audience().targetIds(),
                email, null, 0, 0);
        outbox.enqueue(request.organizationId(), OutboxJob.Type.FANOUT_EVENT, null,
                OutboxKeys.event(request.idempotencyKey()), payload);
    }
}
