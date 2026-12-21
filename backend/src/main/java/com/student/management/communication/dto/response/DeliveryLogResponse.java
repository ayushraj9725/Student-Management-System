package com.student.management.communication.dto.response;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.entity.DeliveryLog;
import com.student.management.communication.enums.NotificationSourceType;

import java.time.ZonedDateTime;

public record DeliveryLogResponse(Long id, NotificationSourceType sourceType, Long sourceId, String eventCode,
                                  Long recipientUserId, String recipientAddress, NotificationChannel channel,
                                  DeliveryLog.Status status, String providerName, String providerMessageId,
                                  String errorMessage, int attemptCount, ZonedDateTime sentAt) {
    public static DeliveryLogResponse from(DeliveryLog d) {
        return new DeliveryLogResponse(d.getId(), d.getSourceType(), d.getSourceId(), d.getEventCode(),
                d.getRecipientUserId(), d.getRecipientAddress(), d.getChannel(), d.getStatus(), d.getProviderName(),
                d.getProviderMessageId(), d.getErrorMessage(), d.getAttemptCount(), d.getSentAt());
    }
}
