package com.student.management.communication.controller;

import com.student.management.communication.dto.request.InboxQuery;
import com.student.management.communication.dto.response.InboxPageResponse;
import com.student.management.communication.dto.response.MarkAllReadResponse;
import com.student.management.communication.dto.response.MarkReadResponse;
import com.student.management.communication.dto.response.UnreadCountResponse;
import com.student.management.communication.service.InboxService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/notifications")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class InboxController {
    private final InboxService inboxService;

    @GetMapping("/unread-count")
    public UnreadCountResponse getUnreadCount(@PathVariable String slug) {
        return inboxService.getUnreadCount(slug);
    }

    @GetMapping({"", "/"})
    public InboxPageResponse getInbox(@PathVariable String slug, @Valid @ModelAttribute InboxQuery query) {
        return inboxService.getInbox(slug, query);
    }

    @PatchMapping("/{id}/read")
    public MarkReadResponse markRead(@PathVariable String slug, @PathVariable Long id) {
        return inboxService.markRead(slug, id);
    }

    @PatchMapping("/read-all")
    public MarkAllReadResponse markAllRead(@PathVariable String slug) {
        return inboxService.markAllRead(slug);
    }
}
