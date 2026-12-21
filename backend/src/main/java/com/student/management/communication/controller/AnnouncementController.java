package com.student.management.communication.controller;

import com.student.management.applications.security.RequiresApplication;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.dto.request.CreateAnnouncementRequest;
import com.student.management.communication.dto.response.AnnouncementDetailResponse;
import com.student.management.communication.dto.response.AnnouncementResponse;
import com.student.management.communication.dto.response.AudienceOptionsResponse;
import com.student.management.communication.dto.response.PageResponse;
import com.student.management.communication.entity.Announcement;
import com.student.management.communication.service.AnnouncementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/communication")
@RequiresApplication("COMMUNICATION")
@RequiredArgsConstructor
public class AnnouncementController {
    private static final String CAN_READ =
            "@perm.hasAny('communication:read', 'communication:broadcast', 'communication:manage')";

    private final AnnouncementService announcementService;

    @PostMapping("/announcements")
    @PreAuthorize("@perm.has('communication:broadcast')")
    public ResponseEntity<AnnouncementResponse> publish(@PathVariable String slug,
                                                        @Valid @RequestBody CreateAnnouncementRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(announcementService.publish(slug, request));
    }

    @GetMapping("/announcements")
    @PreAuthorize(CAN_READ)
    public PageResponse<AnnouncementResponse> list(@PathVariable String slug,
                                                   @RequestParam(required = false) NotificationCategory category,
                                                   @RequestParam(required = false) NotificationPriority priority,
                                                   @RequestParam(required = false) Announcement.Status status,
                                                   @RequestParam(required = false) String search,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return announcementService.list(slug, category, priority, status, search, page, size);
    }

    @GetMapping("/announcements/{id}")
    @PreAuthorize(CAN_READ)
    public AnnouncementDetailResponse get(@PathVariable String slug, @PathVariable Long id) {
        return announcementService.get(slug, id);
    }

    @GetMapping("/audience-options")
    @PreAuthorize("@perm.hasAny('communication:broadcast', 'communication:manage')")
    public AudienceOptionsResponse audienceOptions(@PathVariable String slug) {
        return announcementService.audienceOptions(slug);
    }
}
