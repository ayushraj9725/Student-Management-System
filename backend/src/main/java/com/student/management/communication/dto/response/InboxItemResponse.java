package com.student.management.communication.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.enums.NotificationSourceType;
import lombok.Builder;

import java.time.ZonedDateTime;

@Builder
public record InboxItemResponse(
        Long id,
        NotificationSourceType sourceType,
        Long sourceId,
        String eventCode,
        String title,
        String message,
        NotificationCategory category,
        NotificationPriority priority,
        String actionUrl,
        @JsonProperty("isRead") boolean read,
        ZonedDateTime readAt,
        ZonedDateTime createdAt
) {}
