package com.student.management.communication.mapper;

import com.student.management.communication.dto.response.AnnouncementDetailResponse;
import com.student.management.communication.dto.response.AnnouncementResponse;
import com.student.management.communication.entity.Announcement;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Arrays;
import java.util.List;

/**
 * Entity to response mapping. Hand-written because two columns hold JSON lists (channels, target IDs).
 */
@Component
@RequiredArgsConstructor
public class AnnouncementMapper {
    private final ObjectMapper json;

    public AnnouncementResponse toResponse(Announcement a) {
        return new AnnouncementResponse(a.getId(), a.getTitle(), a.getCategory(), a.getPriority(),
                a.getAudienceType(), channels(a), a.getStatus(), a.getTotalRecipients(),
                a.getPublishedBy(), a.getPublishedAt());
    }

    public AnnouncementDetailResponse toDetail(Announcement a, AnnouncementDetailResponse.DeliverySummary summary) {
        return new AnnouncementDetailResponse(a.getId(), a.getTitle(), a.getMessage(), a.getCategory(),
                a.getPriority(), a.getActionUrl(), a.getAudienceType(), targetIds(a), channels(a), a.getStatus(),
                a.getTotalRecipients(), summary, a.getPublishedBy(), a.getPublishedAt());
    }

    private List<String> channels(Announcement a) {
        return Arrays.asList(json.readValue(a.getChannelsJson(), String[].class));
    }

    private List<Long> targetIds(Announcement a) {
        return Arrays.asList(json.readValue(a.getAudienceTargetsJson(), Long[].class));
    }
}
