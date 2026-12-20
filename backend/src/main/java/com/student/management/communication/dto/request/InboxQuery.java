package com.student.management.communication.dto.request;

import com.student.management.communication.api.NotificationCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Builder;

@Builder
public record InboxQuery(
        Boolean unreadOnly,
        NotificationCategory category,
        @Min(0) Integer page,
        @Min(1) @Max(MAX_SIZE) Integer size,
        String sort
) {
    public static final int MAX_SIZE = 100;

    public InboxQuery {
        if (unreadOnly == null) unreadOnly = false;
        if (page == null) page = 0;
        if (size == null) size = 20;
        if (sort == null) sort = "createdAt,desc";
    }
}
