package com.student.management.communication.controller;

import com.student.management.applications.security.RequiresApplication;
import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.dto.request.UpdateCommunicationSettingsRequest;
import com.student.management.communication.dto.request.UpdateEventChannelRuleRequest;
import com.student.management.communication.dto.request.UpsertTemplateRequest;
import com.student.management.communication.dto.response.*;
import com.student.management.shared.dto.PageResponse;
import com.student.management.communication.entity.DeliveryLog;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.communication.service.CommunicationSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/communication")
@RequiresApplication("COMMUNICATION")
@PreAuthorize("@perm.has('communication:manage')")
@RequiredArgsConstructor
public class CommunicationSettingsController {
    private final CommunicationSettingsService service;

    @GetMapping("/settings")
    public CommunicationSettingsResponse getSettings(@PathVariable String slug) {
        return service.getSettings(slug);
    }

    @PutMapping("/settings")
    public CommunicationSettingsResponse updateSettings(@PathVariable String slug,
                                                        @Valid @RequestBody UpdateCommunicationSettingsRequest request) {
        return service.updateSettings(slug, request);
    }

    @GetMapping("/event-rules")
    public List<EventChannelRuleResponse> listEventRules(@PathVariable String slug) {
        return service.listEventRules(slug);
    }

    @PutMapping("/event-rules/{eventCode}")
    public EventChannelRuleResponse updateEventRule(@PathVariable String slug, @PathVariable String eventCode,
                                                    @Valid @RequestBody UpdateEventChannelRuleRequest request) {
        return service.updateEventRule(slug, eventCode, request);
    }

    @GetMapping("/templates")
    public List<TemplateResponse> listTemplates(@PathVariable String slug,
                                                @RequestParam(required = false) NotificationChannel channel) {
        return service.listTemplates(slug, channel);
    }

    @PutMapping("/templates/{templateKey}/{channel}")
    public TemplateResponse upsertTemplate(@PathVariable String slug, @PathVariable String templateKey,
                                           @PathVariable NotificationChannel channel,
                                           @Valid @RequestBody UpsertTemplateRequest request) {
        return service.upsertTemplate(slug, templateKey, channel, request);
    }

    @GetMapping("/delivery-logs")
    public PageResponse<DeliveryLogResponse> deliveryLogs(@PathVariable String slug,
                                                          @RequestParam(required = false) NotificationChannel channel,
                                                          @RequestParam(required = false) DeliveryLog.Status status,
                                                          @RequestParam(required = false) NotificationSourceType sourceType,
                                                          @RequestParam(required = false) Long sourceId,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        return service.listDeliveryLogs(slug, channel, status, sourceType, sourceId, page, size);
    }
}
