package com.student.management.communication.outbox.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.student.management.communication.api.AudienceTargetType;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.enums.NotificationSourceType;

import java.util.List;

/**
 * Work description of a fan-out job. {@code sourceId} is the announcement ID, or null for system
 * events (the job ID is used instead). {@code lastCursor} and {@code processed} are the resumable
 * checkpoint: the last user ID handled and how many recipients are already done.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FanoutPayload(
        NotificationSourceType sourceType,
        Long sourceId,
        String eventCode,
        String templateKey,
        NotificationCategory category,
        NotificationPriority priority,
        String title,
        String message,
        String actionUrl,
        AudienceTargetType audienceType,
        List<Long> targetIds,
        boolean email,
        Long publishedBy,
        long lastCursor,
        int processed
) {
    public FanoutPayload {
        targetIds = targetIds == null ? List.of() : List.copyOf(targetIds);
    }

    public FanoutPayload withCheckpoint(long cursor, int processedTotal) {
        return new FanoutPayload(sourceType, sourceId, eventCode, templateKey, category, priority, title, message,
                actionUrl, audienceType, targetIds, email, publishedBy, cursor, processedTotal);
    }
}
