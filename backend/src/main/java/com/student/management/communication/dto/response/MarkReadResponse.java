package com.student.management.communication.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.time.ZonedDateTime;

@Builder
public record MarkReadResponse(Long id, @JsonProperty("isRead") boolean read, ZonedDateTime readAt) {}
