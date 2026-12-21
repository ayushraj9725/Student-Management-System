package com.student.management.communication.dto.response;

import com.student.management.communication.api.AudienceTargetType;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.entity.Announcement;

import java.time.ZonedDateTime;
import java.util.List;

public record AnnouncementDetailResponse(
        Long id,
        String title,
        String message,
        NotificationCategory category,
        NotificationPriority priority,
        String actionUrl,
        AudienceTargetType audienceType,
        List<Long> audienceTargetIds,
        List<String> channels,
        Announcement.Status status,
        int totalRecipients,
        DeliverySummary deliverySummary,
        Long publishedBy,
        ZonedDateTime publishedAt
) {
    /** How far delivery has got: in-app rows created, and each email outcome. */
    public record DeliverySummary(long inAppDelivered, long emailQueued, long emailSent,
                                  long emailFailed, long emailSkipped) {}
}
