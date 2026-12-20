package com.student.management.communication.dto.response;

import com.student.management.communication.api.AudienceTargetType;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.entity.Announcement;

import java.time.ZonedDateTime;
import java.util.List;

public record AnnouncementResponse(
        Long id,
        String title,
        NotificationCategory category,
        NotificationPriority priority,
        AudienceTargetType audienceType,
        List<String> channels,
        Announcement.Status status,
        int totalRecipients,
        Long publishedBy,
        ZonedDateTime publishedAt
) {}
