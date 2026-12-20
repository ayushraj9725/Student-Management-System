package com.student.management.communication.outbox;

import com.student.management.communication.api.AudienceSpec;
import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.audience.AudienceRecipient;
import com.student.management.communication.audience.AudienceResolver;
import com.student.management.communication.audience.AudienceResolverRegistry;
import com.student.management.communication.entity.Announcement;
import com.student.management.communication.entity.DeliveryLog;
import com.student.management.communication.entity.OutboxJob;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.communication.outbox.payload.ExternalPayload;
import com.student.management.communication.outbox.payload.FanoutPayload;
import com.student.management.communication.repository.AnnouncementRepository;
import com.student.management.communication.repository.CommunicationSettingsRepository;
import com.student.management.communication.repository.DeliveryLogRepository;
import com.student.management.communication.repository.UserNotificationRepository;
import com.student.management.communication.service.EffectiveTemplateService;
import com.student.management.communication.service.TemplateRendererService;
import com.student.management.platform.api.OrganizationDirectory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Delivers one announcement or system event to its audience: resolves recipients in keyset chunks of 200,
 * writes each chunk's inbox rows (one statement) and queued email logs, and advances the checkpoint in the
 * same transaction. A crash therefore resumes at the next chunk and never duplicates rows.
 */
@Slf4j
@Component
public class FanoutJobHandler implements OutboxJobHandler {
    private final ObjectMapper mapper;
    private final AudienceResolverRegistry resolvers;
    private final InboxBulkWriter inbox;
    private final UserNotificationRepository notifications;
    private final DeliveryLogRepository deliveryLogs;
    private final AnnouncementRepository announcements;
    private final CommunicationSettingsRepository settings;
    private final OrganizationDirectory organizations;
    private final EffectiveTemplateService templates;
    private final TemplateRendererService renderer;
    private final OutboxService outbox;
    private final OutboxJobStateService state;
    private final TransactionTemplate tx;

    public FanoutJobHandler(ObjectMapper mapper, AudienceResolverRegistry resolvers, InboxBulkWriter inbox,
                            UserNotificationRepository notifications, DeliveryLogRepository deliveryLogs,
                            AnnouncementRepository announcements, CommunicationSettingsRepository settings,
                            OrganizationDirectory organizations, EffectiveTemplateService templates,
                            TemplateRendererService renderer, OutboxService outbox, OutboxJobStateService state,
                            PlatformTransactionManager transactionManager) {
        this.mapper = mapper;
        this.resolvers = resolvers;
        this.inbox = inbox;
        this.notifications = notifications;
        this.deliveryLogs = deliveryLogs;
        this.announcements = announcements;
        this.settings = settings;
        this.organizations = organizations;
        this.templates = templates;
        this.renderer = renderer;
        this.outbox = outbox;
        this.state = state;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @Override
    public boolean handles(OutboxJob.Type type) {
        return type == OutboxJob.Type.FANOUT_ANNOUNCEMENT || type == OutboxJob.Type.FANOUT_EVENT;
    }

    @Override
    public void handle(ClaimedJob job) {
        Long orgId = job.organizationId();
        FanoutPayload payload = mapper.readValue(job.payloadJson(), FanoutPayload.class);
        String schoolName = schoolName(orgId);
        Long sourceId = payload.sourceId() != null ? payload.sourceId() : job.id();
        AudienceSpec spec = new AudienceSpec(payload.audienceType(), payload.targetIds());
        AudienceResolver resolver = resolvers.forType(payload.audienceType());
        var inAppTemplate = templates.resolve(orgId, payload.templateKey(), NotificationChannel.IN_APP);

        long cursor = payload.lastCursor();
        int processed = payload.processed();
        List<AudienceRecipient> chunk;
        do {
            chunk = resolver.resolveChunk(orgId, spec, cursor, AudienceResolver.CHUNK_SIZE);
            if (chunk.isEmpty()) break;
            long nextCursor = chunk.getLast().userId();
            int total = processed + chunk.size();
            List<AudienceRecipient> current = chunk;
            tx.executeWithoutResult(status -> {
                writeChunk(job, payload, sourceId, schoolName, inAppTemplate.body(), current);
                state.saveCheckpoint(job.id(), mapper.writeValueAsString(payload.withCheckpoint(nextCursor, total)));
            });
            cursor = nextCursor;
            processed = total;
        } while (chunk.size() == AudienceResolver.CHUNK_SIZE);

        if (payload.sourceType() == NotificationSourceType.ANNOUNCEMENT) {
            int total = processed;
            tx.executeWithoutResult(status -> announcements.updateProgress(
                    sourceId, orgId, Announcement.Status.COMPLETED, total, OutboxJobStateService.now()));
        }
        log.info("operation=fanout outcome=completed jobId={} organizationId={} source={} recipients={} email={}",
                job.id(), orgId, payload.sourceType(), processed, payload.email());
    }

    private void writeChunk(ClaimedJob job, FanoutPayload p, Long sourceId, String schoolName,
                            String inAppBody, List<AudienceRecipient> chunk) {
        Long orgId = job.organizationId();
        List<Long> ids = chunk.stream().map(AudienceRecipient::userId).toList();
        Set<Long> already = new HashSet<>(notifications.findExistingRecipientIds(orgId, p.sourceType(), sourceId, ids));
        List<InboxBulkWriter.Row> rows = chunk.stream().filter(r -> !already.contains(r.userId()))
                .map(r -> new InboxBulkWriter.Row(r.userId(), inAppMessage(inAppBody, p, schoolName, r))).toList();
        inbox.insert(new InboxBulkWriter.Header(orgId, p.sourceType(), sourceId, p.eventCode(), p.title(),
                p.category(), p.priority(), p.actionUrl(), p.publishedBy()), rows);
        if (p.email()) queueEmail(job, p, sourceId, chunk);
    }

    private String inAppMessage(String body, FanoutPayload p, String schoolName, AudienceRecipient recipient) {
        Map<String, String> vars = new HashMap<>();
        vars.put("schoolName", schoolName);
        vars.put("recipientName", recipient.fullName());
        vars.put("title", p.title());
        vars.put("message", p.message());
        vars.put("actionUrl", p.actionUrl());
        String text = renderer.renderInApp(body, vars);
        return text.isBlank() ? p.message() : text;
    }

    private void queueEmail(ClaimedJob job, FanoutPayload p, Long sourceId, List<AudienceRecipient> chunk) {
        Long orgId = job.organizationId();
        List<Long> ids = chunk.stream().map(AudienceRecipient::userId).toList();
        Set<Long> logged = new HashSet<>(deliveryLogs.findExistingRecipientIds(
                orgId, p.sourceType(), sourceId, NotificationChannel.EMAIL, ids));
        List<DeliveryLog> fresh = chunk.stream().filter(r -> !logged.contains(r.userId())).<DeliveryLog>map(r -> {
            boolean hasEmail = r.email() != null && !r.email().isBlank();
            return DeliveryLog.builder().organizationId(orgId).sourceType(p.sourceType()).sourceId(sourceId)
                    .eventCode(p.eventCode()).recipientUserId(r.userId()).channel(NotificationChannel.EMAIL)
                    .recipientAddress(hasEmail ? clip(r.email().trim()) : "-")
                    .status(hasEmail ? DeliveryLog.Status.QUEUED : DeliveryLog.Status.SKIPPED)
                    .errorMessage(hasEmail ? null : "NO_VALID_EMAIL").build();
        }).toList();
        List<Long> queued = deliveryLogs.saveAll(fresh).stream()
                .filter(l -> l.getStatus() == DeliveryLog.Status.QUEUED).map(DeliveryLog::getId).toList();
        if (queued.isEmpty()) return;
        outbox.enqueue(orgId, OutboxJob.Type.DISPATCH_EXTERNAL, sourceId,
                OutboxKeys.external(job.id(), chunk.getFirst().userId()),
                new ExternalPayload(p.sourceType(), sourceId, p.eventCode(), p.templateKey(),
                        p.title(), p.message(), p.actionUrl(), queued));
    }

    private String schoolName(Long orgId) {
        return settings.findSettings(orgId).map(s -> s.getSenderDisplayName())
                .or(() -> organizations.findProfile(orgId).map(o -> o.name()))
                .orElse("Your school");
    }

    private String clip(String address) {
        return address.length() <= 200 ? address : address.substring(0, 200);
    }
}
