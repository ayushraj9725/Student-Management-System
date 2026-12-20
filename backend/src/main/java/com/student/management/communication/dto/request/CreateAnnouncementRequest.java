package com.student.management.communication.dto.request;

import com.student.management.communication.api.AudienceTargetType;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateAnnouncementRequest(
        @NotBlank @Size(min = 3, max = 200) String title,
        @NotBlank @Size(min = 5, max = 5000) String message,
        @NotNull NotificationCategory category,
        NotificationPriority priority,
        @Size(max = 500) String actionUrl,
        @NotNull AudienceTargetType audienceType,
        @Size(max = 1000) List<Long> audienceTargetIds,
        Boolean syncEmail,
        @Size(max = 100) String idempotencyKey
) {}
