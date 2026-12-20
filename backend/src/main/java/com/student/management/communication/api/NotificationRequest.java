package com.student.management.communication.api;

import com.student.management.communication.catalog.CommunicationEventCatalog;
import lombok.Builder;

import java.util.Objects;

@Builder
public record NotificationRequest(
        Long organizationId,
        String eventCode,
        AudienceSpec audience,
        NotificationCategory category,
        NotificationPriority priority,
        String title,
        String message,
        String actionUrl,
        String idempotencyKey,
        boolean syncExternal
) {
    public NotificationRequest {
        if (organizationId == null || organizationId <= 0) {
            throw new IllegalArgumentException("A positive organizationId is required");
        }
        CommunicationEventCatalog.valueOf(requiredText(eventCode, "eventCode", 100));
        Objects.requireNonNull(audience, "audience is required");
        Objects.requireNonNull(category, "category is required");
        if (priority == null) priority = NotificationPriority.NORMAL;
        requiredText(title, "title", 200);
        requiredText(message, "message", 5000);
        requiredText(idempotencyKey, "idempotencyKey", 150);
        if (actionUrl != null && (actionUrl.length() > 500 || !actionUrl.startsWith("/")
                || actionUrl.startsWith("//") || actionUrl.contains("\\")
                || actionUrl.chars().anyMatch(Character::isISOControl))) {
            throw new IllegalArgumentException("actionUrl must be an application path of at most 500 characters");
        }
    }

    private static String requiredText(String value, String field, int maxLength) {
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw new IllegalArgumentException(field + " must be non-blank and at most " + maxLength + " characters");
        }
        return value;
    }
}
