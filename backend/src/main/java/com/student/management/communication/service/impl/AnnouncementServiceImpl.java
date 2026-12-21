package com.student.management.communication.service.impl;

import com.student.management.communication.api.AudienceSpec;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.audience.AudienceResolverRegistry;
import com.student.management.communication.dto.request.CreateAnnouncementRequest;
import com.student.management.communication.dto.response.AnnouncementDetailResponse;
import com.student.management.communication.dto.response.AnnouncementDetailResponse.DeliverySummary;
import com.student.management.communication.dto.response.AnnouncementResponse;
import com.student.management.communication.dto.response.AudienceOptionsResponse;
import com.student.management.communication.dto.response.PageResponse;
import com.student.management.communication.entity.Announcement;
import com.student.management.communication.entity.DeliveryLog;
import com.student.management.communication.entity.OutboxJob;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.communication.mapper.AnnouncementMapper;
import com.student.management.communication.outbox.OutboxKeys;
import com.student.management.communication.outbox.OutboxService;
import com.student.management.communication.outbox.payload.FanoutPayload;
import com.student.management.communication.repository.AnnouncementRepository;
import com.student.management.communication.repository.DeliveryLogRepository;
import com.student.management.communication.repository.UserNotificationRepository;
import com.student.management.communication.service.AnnouncementService;
import com.student.management.communication.service.CallerContext;
import com.student.management.communication.service.CallerContext.Caller;
import com.student.management.communication.service.ExternalDeliveryPolicy;
import com.student.management.exception.BadRequestException;
import com.student.management.exception.DuplicateResourceException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.api.AudienceDirectory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnnouncementServiceImpl implements AnnouncementService {
    private final AnnouncementRepository announcements;
    private final UserNotificationRepository notifications;
    private final DeliveryLogRepository deliveryLogs;
    private final AudienceResolverRegistry resolvers;
    private final AudienceDirectory directory;
    private final ExternalDeliveryPolicy policy;
    private final OutboxService outbox;
    private final AnnouncementMapper mapper;
    private final ObjectMapper json;

    @Override
    @Transactional
    public AnnouncementResponse publish(String slug, CreateAnnouncementRequest request) {
        Caller caller = CallerContext.require(slug, true);
        requireAppPath(request.actionUrl());
        AudienceSpec audience = audience(request);
        resolvers.forType(audience.targetType());

        boolean wantsEmail = Boolean.TRUE.equals(request.syncEmail());
        boolean email = policy.emailAllowed(caller.organizationId(), null, wantsEmail);
        if (wantsEmail && !email) {
            throw new BadRequestException("Email sync is switched off for your school. "
                    + "Turn it on in communication settings or send in-app only.");
        }

        String key = request.idempotencyKey() == null || request.idempotencyKey().isBlank()
                ? UUID.randomUUID().toString() : request.idempotencyKey().trim();
        String jobKey = OutboxKeys.announcement(key);
        var existing = outbox.findByKey(caller.organizationId(), jobKey);
        if (existing.isPresent()) {
            return announcements.findAnnouncement(existing.get().getReferenceId(), caller.organizationId())
                    .map(mapper::toResponse).orElseThrow(() -> new ResourceNotFoundException("Announcement not found."));
        }

        NotificationPriority priority = request.priority() == null ? NotificationPriority.NORMAL : request.priority();
        Announcement saved = announcements.save(Announcement.builder()
                .organizationId(caller.organizationId()).title(request.title().trim()).message(request.message().trim())
                .category(request.category()).priority(priority).actionUrl(blankToNull(request.actionUrl()))
                .audienceType(audience.targetType()).audienceTargetsJson(json.writeValueAsString(audience.targetIds()))
                .channelsJson(email ? "[\"IN_APP\",\"EMAIL\"]" : "[\"IN_APP\"]")
                .publishedBy(caller.userId()).build());
        OutboxJob job = outbox.enqueue(caller.organizationId(), OutboxJob.Type.FANOUT_ANNOUNCEMENT, saved.getId(), jobKey,
                new FanoutPayload(NotificationSourceType.ANNOUNCEMENT, saved.getId(), null, "GENERAL_ANNOUNCEMENT",
                        saved.getCategory(), priority, saved.getTitle(), saved.getMessage(), saved.getActionUrl(),
                        audience.targetType(), audience.targetIds(), email, caller.userId(), 0, 0));
        if (!saved.getId().equals(job.getReferenceId())) {
            // Another request with the same key won the race a moment ago. Undo this one so no orphan remains.
            throw new DuplicateResourceException("This announcement was already submitted. Please refresh to see it.");
        }
        log.info("operation=announcement_publish organizationId={} announcementId={} userId={} audience={} email={}",
                caller.organizationId(), saved.getId(), caller.userId(), audience.targetType(), email);
        return mapper.toResponse(saved);
    }

    @Override
    public PageResponse<AnnouncementResponse> list(String slug, NotificationCategory category,
                                                   NotificationPriority priority, Announcement.Status status,
                                                   String search, int page, int size) {
        Caller caller = CallerContext.require(slug, false);
        var result = announcements.searchAnnouncements(caller.organizationId(), category, priority, status,
                titlePattern(search), CallerContext.page(page, size));
        return PageResponse.of(result, mapper::toResponse);
    }

    @Override
    public AnnouncementDetailResponse get(String slug, Long id) {
        Caller caller = CallerContext.require(slug, false);
        Announcement a = announcements.findAnnouncement(id, caller.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found."));
        Map<DeliveryLog.Status, Long> email = new HashMap<>();
        for (Object[] row : deliveryLogs.countByStatus(caller.organizationId(), NotificationSourceType.ANNOUNCEMENT,
                id, NotificationChannel.EMAIL)) {
            email.put((DeliveryLog.Status) row[0], (Long) row[1]);
        }
        var summary = new DeliverySummary(
                notifications.countBySource(caller.organizationId(), NotificationSourceType.ANNOUNCEMENT, id),
                email.getOrDefault(DeliveryLog.Status.QUEUED, 0L), email.getOrDefault(DeliveryLog.Status.SENT, 0L),
                email.getOrDefault(DeliveryLog.Status.FAILED, 0L), email.getOrDefault(DeliveryLog.Status.SKIPPED, 0L));
        return mapper.toDetail(a, summary);
    }

    @Override
    public AudienceOptionsResponse audienceOptions(String slug) {
        Caller caller = CallerContext.require(slug, false);
        return new AudienceOptionsResponse(resolvers.supportedTypes(), directory.listGroups(caller.organizationId()),
                directory.listRoles(caller.organizationId()));
    }

    private AudienceSpec audience(CreateAnnouncementRequest request) {
        try {
            return new AudienceSpec(request.audienceType(), request.audienceTargetIds());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(ex.getMessage());
        }
    }

    private void requireAppPath(String url) {
        if (url == null || url.isBlank()) return;
        if (!url.startsWith("/") || url.startsWith("//") || url.contains("\\")
                || url.chars().anyMatch(c -> c <= 0x20 || c == 0x7f)) {
            throw new BadRequestException("actionUrl must be a path inside the application, for example /my-school/dashboard.");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String titlePattern(String search) {
        if (search == null || search.isBlank()) return "%";
        String escaped = search.trim().toLowerCase().replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }
}
