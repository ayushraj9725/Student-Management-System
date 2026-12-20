package com.student.management.communication.service;

import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.dto.request.InboxQuery;
import com.student.management.communication.dto.response.UnreadCountResponse;
import com.student.management.communication.mapper.InboxMapper;
import com.student.management.communication.repository.UserNotificationRepository;
import com.student.management.communication.service.impl.InboxServiceImpl;
import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.shared.context.TenantContext;
import com.student.management.shared.context.TenantContextHolder;
import com.student.management.shared.exception.TenantSuspendedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InboxServiceTest {
    private final UserNotificationRepository repository = mock(UserNotificationRepository.class);
    private final InboxService service = new InboxServiceImpl(repository, mock(InboxMapper.class));

    @BeforeEach
    void setUp() {
        TenantContextHolder.setContext(member(7L, 1L, "alpha"));
    }

    private TenantContext member(Long user, Long org, String slug) {
        return new TenantContext(user, org, 51L, slug, "STAFF", false, false, true);
    }

    @AfterEach
    void clear() {
        TenantContextHolder.clear();
    }

    @Test
    void badgeAndReadAllReturnZeroForAnEmptyInbox() {
        when(repository.countUnread(1L, 7L)).thenReturn(new UnreadCountResponse(0, null));
        var response = service.getUnreadCount("alpha");
        assertEquals(0, response.unreadCount());
        assertNull(response.latestNotificationId());
        assertEquals(0, service.markAllRead("alpha").markedCount());
        verify(repository).markAllRead(eq(1L), eq(7L), any());
    }

    @Test
    void pageUsesRequestedFiltersStableOrderingAndBoundaries() {
        for (int size : List.of(1, 100)) {
            var request = PageRequest.of(3, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
            when(repository.findInbox(1L, 7L, true, NotificationCategory.STAFF, request)).thenReturn(Page.empty(request));
            var result = service.getInbox("alpha", InboxQuery.builder().unreadOnly(true)
                    .category(NotificationCategory.STAFF).page(3).size(size).build());
            assertEquals(3, result.page());
            assertEquals(size, result.size());
            assertTrue(result.content().isEmpty());
            assertEquals(0, result.totalElements());
        }
    }

    @Test
    void invalidPaginationSortingAndIdDoNotReachTheDatabase() {
        for (var query : List.of(InboxQuery.builder().size(0).build(), InboxQuery.builder().size(101).build(),
                InboxQuery.builder().page(-1).build(), InboxQuery.builder().page(Integer.MAX_VALUE).build(),
                InboxQuery.builder().sort("organizationId").build(), InboxQuery.builder().sort("id,invalid").build())) {
            assertThrows(BadRequestException.class, () -> service.getInbox("alpha", query));
        }
        assertThrows(BadRequestException.class, () -> service.markRead("alpha", 0L));
        verifyNoInteractions(repository);
    }

    @Test
    void marksOnlyTheOwnersNotificationAndDoesNotReadBackSuccessfulWrites() {
        when(repository.markRead(eq(43L), eq(1L), eq(7L), any())).thenReturn(1);
        var result = service.markRead("alpha", 43L);
        assertEquals(43L, result.id());
        assertTrue(result.read());
        assertNotNull(result.readAt());
        verify(repository).markRead(43L, 1L, 7L, result.readAt());
        verifyNoMoreInteractions(repository);
    }

    @Test
    void foreignRecipientAndForeignTenantReceiveTheSameNotFound() {
        for (var caller : List.of(member(8L, 1L, "alpha"), member(7L, 2L, "beta"))) {
            TenantContextHolder.setContext(caller);
            var error = assertThrows(ResourceNotFoundException.class,
                    () -> service.markRead(caller.organizationSlug(), 43L));
            assertEquals("Notification not found.", error.getMessage());
            verify(repository).markRead(eq(43L), eq(caller.organizationId()), eq(caller.userId()), any());
            verify(repository).findInboxItem(43L, caller.organizationId(), caller.userId());
        }
    }

    @Test
    void activeMemberOfSuspendedSchoolCanReadButCannotMutateEvenWithoutHttpFilter() {
        TenantContextHolder.setSuspended(true);
        when(repository.countUnread(1L, 7L)).thenReturn(new UnreadCountResponse(1, 43L));
        assertEquals(1, service.getUnreadCount("alpha").unreadCount());
        assertThrows(TenantSuspendedException.class, () -> service.markRead("alpha", 43L));
        assertThrows(TenantSuspendedException.class, () -> service.markAllRead("alpha"));
        verify(repository).countUnread(1L, 7L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void rejectsSlugMismatchInactiveMissingAndReboundContext() {
        assertThrows(ResourceNotFoundException.class, () -> service.getUnreadCount("beta"));
        TenantContextHolder.setTenantId(2L);
        assertThrows(ForbiddenException.class, () -> service.markAllRead("alpha"));
        TenantContextHolder.setContext(new TenantContext(7L, 1L, 51L, "alpha", "STAFF", false, false, false));
        assertThrows(ForbiddenException.class, () -> service.markRead("alpha", 43L));
        TenantContextHolder.clear();
        assertThrows(ForbiddenException.class, () -> service.getInbox("alpha", InboxQuery.builder().build()));
        verifyNoInteractions(repository);
    }
}
