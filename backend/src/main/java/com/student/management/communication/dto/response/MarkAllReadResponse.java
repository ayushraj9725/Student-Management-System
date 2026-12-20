package com.student.management.communication.dto.response;

import lombok.Builder;

@Builder
public record MarkAllReadResponse(int markedCount) {}
