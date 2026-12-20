package com.student.management.communication.service;

import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.dto.request.CreateAnnouncementRequest;
import com.student.management.communication.dto.response.AnnouncementDetailResponse;
import com.student.management.communication.dto.response.AnnouncementResponse;
import com.student.management.communication.dto.response.AudienceOptionsResponse;
import com.student.management.communication.dto.response.PageResponse;
import com.student.management.communication.entity.Announcement;

public interface AnnouncementService {
    /** Saves the announcement and queues its delivery. Repeating the same idempotency key returns the first one. */
    AnnouncementResponse publish(String slug, CreateAnnouncementRequest request);

    PageResponse<AnnouncementResponse> list(String slug, NotificationCategory category, NotificationPriority priority,
                                            Announcement.Status status, String search, int page, int size);

    AnnouncementDetailResponse get(String slug, Long id);

    AudienceOptionsResponse audienceOptions(String slug);
}
