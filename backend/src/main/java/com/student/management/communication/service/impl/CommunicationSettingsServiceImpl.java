package com.student.management.communication.service.impl;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.catalog.CommunicationEventCatalog;
import com.student.management.communication.dto.request.UpdateCommunicationSettingsRequest;
import com.student.management.communication.dto.request.UpdateEventChannelRuleRequest;
import com.student.management.communication.dto.request.UpsertTemplateRequest;
import com.student.management.communication.dto.response.*;
import com.student.management.communication.entity.CommunicationSettings;
import com.student.management.communication.entity.CommunicationTemplate;
import com.student.management.communication.entity.DeliveryLog;
import com.student.management.communication.entity.EventChannelRule;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.communication.repository.*;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.shared.dto.PageResponse;
import com.student.management.communication.service.CommunicationSettingsService;
import com.student.management.communication.service.TemplateRendererService;
import com.student.management.exception.BadRequestException;
import com.student.management.platform.api.OrganizationDirectory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommunicationSettingsServiceImpl implements CommunicationSettingsService {
    private static final String GENERAL_ANNOUNCEMENT = "GENERAL_ANNOUNCEMENT";
    private static final Set<NotificationChannel> TEMPLATE_CHANNELS =
            EnumSet.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL);

    private record Key(String templateKey, NotificationChannel channel) {}

    private final CommunicationSettingsRepository settings;
    private final EventChannelRuleRepository rules;
    private final CommunicationTemplateRepository templates;
    private final DeliveryLogRepository deliveryLogs;
    private final OrganizationDirectory organizations;
    private final TemplateRendererService renderer;

    @Override
    public CommunicationSettingsResponse getSettings(String slug) {
        Caller caller = CallerContext.require(slug, false);
        return settings.findSettings(caller.organizationId()).map(this::toResponse)
                .orElseGet(() -> new CommunicationSettingsResponse(schoolName(caller.organizationId()), null, true, false, false));
    }

    @Override
    @Transactional
    public CommunicationSettingsResponse updateSettings(String slug, UpdateCommunicationSettingsRequest request) {
        Caller caller = CallerContext.require(slug, true);
        CommunicationSettings row = settings.findSettings(caller.organizationId())
                .orElseGet(() -> CommunicationSettings.builder().organizationId(caller.organizationId()).build());
        row.setSenderDisplayName(request.senderDisplayName().trim());
        row.setReplyToEmail(request.replyToEmail() == null || request.replyToEmail().isBlank() ? null : request.replyToEmail().trim());
        row.setEmailSyncEnabled(request.emailSyncEnabled());
        CommunicationSettings saved = settings.save(row);
        log.info("operation=settings_update organizationId={} userId={} emailSync={}",
                caller.organizationId(), caller.userId(), saved.isEmailSyncEnabled());
        return toResponse(saved);
    }

    @Override
    public List<EventChannelRuleResponse> listEventRules(String slug) {
        Caller caller = CallerContext.require(slug, false);
        Map<String, EventChannelRule> saved = new HashMap<>();
        rules.findAllRules(caller.organizationId()).forEach(r -> saved.put(r.getEventCode(), r));
        return Arrays.stream(CommunicationEventCatalog.values()).map(e -> toResponse(e, saved.get(e.name()))).toList();
    }

    @Override
    @Transactional
    public EventChannelRuleResponse updateEventRule(String slug, String eventCode, UpdateEventChannelRuleRequest request) {
        Caller caller = CallerContext.require(slug, true);
        CommunicationEventCatalog event = Arrays.stream(CommunicationEventCatalog.values())
                .filter(e -> e.name().equals(eventCode)).findFirst()
                .orElseThrow(() -> new BadRequestException("Unknown event code: " + eventCode));
        if (!request.inAppEnabled()) {
            throw new BadRequestException("In-app notifications are always on and cannot be switched off.");
        }
        EventChannelRule rule = rules.findEventRule(caller.organizationId(), event.name()).orElseGet(() ->
                EventChannelRule.builder().organizationId(caller.organizationId()).eventCode(event.name()).build());
        rule.setInAppEnabled(true);
        rule.setEmailEnabled(request.emailEnabled());
        log.info("operation=event_rule_update organizationId={} userId={} eventCode={} email={}",
                caller.organizationId(), caller.userId(), event.name(), request.emailEnabled());
        return toResponse(event, rules.save(rule));
    }

    @Override
    public List<TemplateResponse> listTemplates(String slug, NotificationChannel channel) {
        Caller caller = CallerContext.require(slug, false);
        Map<Key, TemplateResponse> merged = new TreeMap<>(Comparator.comparing(Key::templateKey)
                .thenComparing(k -> k.channel().name()));
        templates.findPlatformDefaults().forEach(t -> merged.put(key(t), toResponse(t, false)));
        templates.findOverrides(caller.organizationId()).forEach(t -> merged.put(key(t), toResponse(t, true)));
        return merged.values().stream().filter(t -> channel == null || t.channel() == channel).toList();
    }

    @Override
    @Transactional
    public TemplateResponse upsertTemplate(String slug, String templateKey, NotificationChannel channel,
                                           UpsertTemplateRequest request) {
        Caller caller = CallerContext.require(slug, true);
        if (!knownKey(templateKey)) throw new BadRequestException("Unknown template key: " + templateKey);
        if (!TEMPLATE_CHANNELS.contains(channel)) {
            throw new BadRequestException("Templates are available for IN_APP and EMAIL only for now.");
        }
        String subject = request.subjectTemplate() == null ? "" : request.subjectTemplate().trim();
        if (channel == NotificationChannel.EMAIL && subject.isEmpty()) {
            throw new BadRequestException("An email template needs a subject.");
        }
        Set<String> unknown = new LinkedHashSet<>(renderer.unknownPlaceholders(subject));
        unknown.addAll(renderer.unknownPlaceholders(request.bodyTemplate()));
        if (!unknown.isEmpty()) {
            throw new BadRequestException("Unknown placeholders: " + String.join(", ", unknown)
                    + ". Allowed: " + String.join(", ", new TreeSet<>(TemplateRendererService.ALLOWED_VARIABLES)) + ".");
        }
        CommunicationTemplate row = templates.findOverride(caller.organizationId(), templateKey, channel).orElseGet(() ->
                CommunicationTemplate.builder().organizationId(caller.organizationId()).templateKey(templateKey)
                        .channel(channel).bodyTemplate("").build());
        row.setSubjectTemplate(subject.isEmpty() ? null : subject);
        row.setBodyTemplate(request.bodyTemplate().trim());
        row.setExternalTemplateId(request.externalTemplateId() == null || request.externalTemplateId().isBlank()
                ? null : request.externalTemplateId().trim());
        row.setActive(request.active() == null || request.active());
        log.info("operation=template_update organizationId={} userId={} templateKey={} channel={}",
                caller.organizationId(), caller.userId(), templateKey, channel);
        return toResponse(templates.save(row), true);
    }

    @Override
    public PageResponse<DeliveryLogResponse> listDeliveryLogs(String slug, NotificationChannel channel,
                                                              DeliveryLog.Status status, NotificationSourceType sourceType,
                                                              Long sourceId, int page, int size) {
        Caller caller = CallerContext.require(slug, false);
        return PageResponse.of(deliveryLogs.searchDeliveryLogs(caller.organizationId(), channel, status, sourceType,
                sourceId, CallerContext.page(page, size)), DeliveryLogResponse::from);
    }

    private boolean knownKey(String key) {
        return GENERAL_ANNOUNCEMENT.equals(key) || Arrays.stream(CommunicationEventCatalog.values())
                .anyMatch(e -> e.name().equals(key));
    }

    private Key key(CommunicationTemplate t) {
        return new Key(t.getTemplateKey(), t.getChannel());
    }

    private String schoolName(Long organizationId) {
        return organizations.findProfile(organizationId).map(p -> p.name()).orElse("Your school");
    }

    private CommunicationSettingsResponse toResponse(CommunicationSettings s) {
        return new CommunicationSettingsResponse(s.getSenderDisplayName(), s.getReplyToEmail(), s.isEmailSyncEnabled(),
                s.isWhatsappSyncEnabled(), s.isSmsSyncEnabled());
    }

    private EventChannelRuleResponse toResponse(CommunicationEventCatalog e, EventChannelRule r) {
        return new EventChannelRuleResponse(e.name(), e.getModuleCode(), e.getDescription(),
                r == null || r.isInAppEnabled(), r == null ? e.isEmailEnabledByDefault() : r.isEmailEnabled(),
                r != null && r.isWhatsappEnabled(), r != null && r.isSmsEnabled());
    }

    private TemplateResponse toResponse(CommunicationTemplate t, boolean customized) {
        return new TemplateResponse(t.getTemplateKey(), t.getChannel(), t.getSubjectTemplate(), t.getBodyTemplate(),
                t.getExternalTemplateId(), t.isActive(), customized);
    }
}
