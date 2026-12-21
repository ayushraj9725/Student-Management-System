package com.student.management.communication.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpsertTemplateRequest(
        @Size(max = 250) String subjectTemplate,
        @NotBlank @Size(max = 5000) String bodyTemplate,
        @Size(max = 150) String externalTemplateId,
        @JsonProperty("isActive") Boolean active
) {}
