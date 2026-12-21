package com.student.management.communication.repository.projection;

import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.enums.NotificationSourceType;

import java.time.ZonedDateTime;

public interface InboxItemView {
    Long getId();
    NotificationSourceType getSourceType();
    Long getSourceId();
    String getEventCode();
    String getTitle();
    String getMessage();
    NotificationCategory getCategory();
    NotificationPriority getPriority();
    String getActionUrl();
    boolean isRead();
    ZonedDateTime getReadAt();
    ZonedDateTime getCreatedAt();
}
