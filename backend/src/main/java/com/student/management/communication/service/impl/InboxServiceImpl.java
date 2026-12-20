package com.student.management.communication.service.impl;

import com.student.management.communication.dto.request.InboxQuery;
import com.student.management.communication.dto.response.InboxPageResponse;
import com.student.management.communication.dto.response.MarkAllReadResponse;
import com.student.management.communication.dto.response.MarkReadResponse;
import com.student.management.communication.dto.response.UnreadCountResponse;
import com.student.management.communication.mapper.InboxMapper;
import com.student.management.communication.repository.UserNotificationRepository;
import com.student.management.communication.service.InboxService;
import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.shared.context.TenantContext;
import com.student.management.shared.context.TenantContextHolder;
import com.student.management.shared.exception.TenantSuspendedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InboxServiceImpl implements InboxService {
    private final UserNotificationRepository notifications;
    private final InboxMapper mapper;

    private record Owner(Long organizationId, Long userId) {}

    private Owner requireOwner(String slug) {
        TenantContext context = TenantContextHolder.getContext();
        if (context == null || !context.hasTenant() || !context.activeMembership()
                || context.userId() == null || context.membershipId() == null) {
            throw new ForbiddenException("Active tenant membership is required.");
        }
        if (!slug.equals(context.organizationSlug())) {
            throw new ResourceNotFoundException("Inbox not found.");
        }
        return new Owner(TenantContextHolder.requireTenantId(), context.userId());
    }

    private Owner requireWritableOwner(String slug) {
        Owner owner = requireOwner(slug);
        if (TenantContextHolder.isSuspended()) {
            throw new TenantSuspendedException("Write and edit operations are disabled in read-only mode.");
        }
        return owner;
    }

    @Override
    public UnreadCountResponse getUnreadCount(String slug) {
        Owner owner = requireOwner(slug);
        var result = notifications.countUnread(owner.organizationId(), owner.userId());
        log.debug("operation=inbox.count organizationId={} userId={} unreadCount={}",
                owner.organizationId(), owner.userId(), result.unreadCount());
        return result;
    }

    @Override
    public InboxPageResponse getInbox(String slug, InboxQuery query) {
        Owner owner = requireOwner(slug);
        if (query.page() < 0 || query.size() < 1 || query.size() > InboxQuery.MAX_SIZE
                || (long) query.page() * query.size() > Integer.MAX_VALUE) {
            throw new BadRequestException("Invalid page or size. Size must be between 1 and 100.");
        }
        var request = PageRequest.of(query.page(), query.size(), inboxSort(query.sort()));
        var page = notifications.findInbox(owner.organizationId(), owner.userId(), query.unreadOnly(),
                query.category(), request);
        log.debug("operation=inbox.list organizationId={} userId={} page={} size={} returned={}",
                owner.organizationId(), owner.userId(), page.getNumber(), page.getSize(), page.getNumberOfElements());
        return new InboxPageResponse(mapper.toResponses(page.getContent()), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    private Sort inboxSort(String sort) {
        String[] parts = sort.split(",", 2);
        String property = switch (parts[0]) {
            case "id", "createdAt", "readAt", "title", "category", "priority" -> parts[0];
            case "isRead" -> "read";
            default -> throw new BadRequestException("Unsupported inbox sort field.");
        };
        Sort.Direction direction = parts.length == 1 ? Sort.Direction.ASC : Sort.Direction.fromOptionalString(parts[1])
                .orElseThrow(() -> new BadRequestException("Sort direction must be asc or desc."));
        return property.equals("id") ? Sort.by(direction, "id") : Sort.by(direction, property, "id");
    }

    @Override
    @Transactional
    public MarkReadResponse markRead(String slug, Long id) {
        Owner owner = requireWritableOwner(slug);
        if (id <= 0) throw new BadRequestException("Notification ID must be positive.");
        var now = ZonedDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        if (notifications.markRead(id, owner.organizationId(), owner.userId(), now) == 1) {
            afterCommit(() -> log.info("operation=inbox.mark_read outcome=committed organizationId={} userId={} notificationId={}",
                    owner.organizationId(), owner.userId(), id));
            return new MarkReadResponse(id, true, now);
        }
        var existing = notifications.findInboxItem(id, owner.organizationId(), owner.userId())
                .map(mapper::toReadResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found."));
        log.debug("operation=inbox.mark_read outcome=unchanged organizationId={} userId={} notificationId={}",
                owner.organizationId(), owner.userId(), id);
        return existing;
    }

    @Override
    @Transactional
    public MarkAllReadResponse markAllRead(String slug) {
        Owner owner = requireWritableOwner(slug);
        int count = notifications.markAllRead(owner.organizationId(), owner.userId(), ZonedDateTime.now(ZoneOffset.UTC));
        if (count > 0) {
            afterCommit(() -> log.info("operation=inbox.mark_all_read outcome=committed organizationId={} userId={} markedCount={}",
                    owner.organizationId(), owner.userId(), count));
        } else {
            log.debug("operation=inbox.mark_all_read outcome=unchanged organizationId={} userId={}",
                    owner.organizationId(), owner.userId());
        }
        return new MarkAllReadResponse(count);
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
