package com.student.management.communication.service;

import com.student.management.communication.dto.request.InboxQuery;
import com.student.management.communication.dto.response.InboxPageResponse;
import com.student.management.communication.dto.response.MarkAllReadResponse;
import com.student.management.communication.dto.response.MarkReadResponse;
import com.student.management.communication.dto.response.UnreadCountResponse;

public interface InboxService {
    UnreadCountResponse getUnreadCount(String slug);

    InboxPageResponse getInbox(String slug, InboxQuery query);

    MarkReadResponse markRead(String slug, Long id);

    MarkAllReadResponse markAllRead(String slug);
}
