package com.student.management.communication.outbox.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.student.management.communication.enums.NotificationSourceType;

/**
 * The part every payload shares; lets the engine update an announcement without knowing the job type.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SourceRef(NotificationSourceType sourceType, Long sourceId) {}
