package com.student.management.communication.service;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.dto.request.UpdateCommunicationSettingsRequest;
import com.student.management.communication.dto.request.UpdateEventChannelRuleRequest;
import com.student.management.communication.dto.request.UpsertTemplateRequest;
import com.student.management.communication.dto.response.CommunicationSettingsResponse;
import com.student.management.communication.dto.response.DeliveryLogResponse;
import com.student.management.communication.dto.response.EventChannelRuleResponse;
import com.student.management.communication.dto.response.PageResponse;
import com.student.management.communication.dto.response.TemplateResponse;
import com.student.management.communication.entity.DeliveryLog;
import com.student.management.communication.enums.NotificationSourceType;

import java.util.List;

/**
 * Each school's own communication choices: sender name, email on/off, per-event email rule, wording, and
 * the log of what was actually delivered.
 */
public interface CommunicationSettingsService {
    CommunicationSettingsResponse getSettings(String slug);

    CommunicationSettingsResponse updateSettings(String slug, UpdateCommunicationSettingsRequest request);

    List<EventChannelRuleResponse> listEventRules(String slug);

    EventChannelRuleResponse updateEventRule(String slug, String eventCode, UpdateEventChannelRuleRequest request);

    List<TemplateResponse> listTemplates(String slug, NotificationChannel channel);

    TemplateResponse upsertTemplate(String slug, String templateKey, NotificationChannel channel, UpsertTemplateRequest request);

    PageResponse<DeliveryLogResponse> listDeliveryLogs(String slug, NotificationChannel channel, DeliveryLog.Status status,
                                                       NotificationSourceType sourceType, Long sourceId, int page, int size);
}
