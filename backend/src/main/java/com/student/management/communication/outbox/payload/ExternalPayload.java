package com.student.management.communication.outbox.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.student.management.communication.enums.NotificationSourceType;

import java.util.List;

/**
 * One external-send job: up to 200 queued delivery-log rows of the same message.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ExternalPayload(
        NotificationSourceType sourceType,
        Long sourceId,
        String eventCode,
        String templateKey,
        String title,
        String message,
        String actionUrl,
        List<Long> logIds
) {
    public ExternalPayload {
        logIds = logIds == null ? List.of() : List.copyOf(logIds);
    }
}
