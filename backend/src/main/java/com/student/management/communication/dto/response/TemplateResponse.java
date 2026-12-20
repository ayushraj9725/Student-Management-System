package com.student.management.communication.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.student.management.communication.api.NotificationChannel;

public record TemplateResponse(String templateKey, NotificationChannel channel, String subjectTemplate,
                               String bodyTemplate, String externalTemplateId,
                               @JsonProperty("isActive") boolean active,
                               @JsonProperty("isCustomized") boolean customized) {}
