package com.student.management.communication.dto.response;

import lombok.Builder;

import java.util.List;

@Builder
public record InboxPageResponse(
        List<InboxItemResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {}
