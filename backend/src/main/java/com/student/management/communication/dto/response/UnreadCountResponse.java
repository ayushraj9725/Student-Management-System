package com.student.management.communication.dto.response;

import lombok.Builder;

@Builder
public record UnreadCountResponse(long unreadCount, Long latestNotificationId) {}
