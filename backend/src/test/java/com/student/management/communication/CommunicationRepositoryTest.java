package com.student.management.communication;

import com.student.management.communication.api.*;
import com.student.management.communication.entity.*;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.communication.repository.*;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("h2")
class CommunicationRepositoryTest {
    private static final PageRequest FIRST = PageRequest.of(0, 20);
    private static final String EVENT = "IAM_ROLE_ASSIGNED";

    @Test
    void inboxIsScopedBySchoolAndRecipient(@Autowired UserNotificationRepository inbox,
                                            @Autowired EntityManager em) {
        UserNotification item = inbox.save(notification(1L, 10L, false));
        inbox.save(notification(2L, 10L, false));
        inbox.save(notification(1L, 11L, false));
        inbox.save(notification(1L, 10L, true));
        em.flush();
        em.clear();
        assertTrue(inbox.findInboxItem(item.getId(), 2L, 10L).isEmpty());
        assertTrue(inbox.findInboxItem(item.getId(), 1L, 11L).isEmpty());
        var stored = inbox.findInboxItem(item.getId(), 1L, 10L).orElseThrow();
        assertNotNull(stored.getCreatedAt());
        assertNotNull(stored.getUpdatedAt());
        assertEquals(NotificationPriority.NORMAL, stored.getPriority());
        assertEquals(2, inbox.findInbox(1L, 10L, false, null, FIRST).getTotalElements());
        var badge = inbox.countUnread(1L, 10L);
        assertEquals(1, badge.unreadCount());
        assertEquals(item.getId(), badge.latestNotificationId());
        var empty = inbox.countUnread(3L, 10L);
        assertEquals(0, empty.unreadCount());
        assertNull(empty.latestNotificationId());
    }

    @Test
    void announcementAndLogQueriesExcludeOtherSchools(@Autowired AnnouncementRepository announcements,
                                                       @Autowired DeliveryLogRepository logs,
                                                       @Autowired EntityManager em) {
        Announcement notice = announcements.save(Announcement.builder().organizationId(1L)
                .title("Meeting").message("Staff meeting").category(NotificationCategory.STAFF)
                .audienceType(AudienceTargetType.ALL_TENANT_USERS).publishedBy(7L).build());
        DeliveryLog log = logs.save(DeliveryLog.builder().organizationId(1L)
                .sourceType(NotificationSourceType.ANNOUNCEMENT).sourceId(notice.getId())
                .recipientAddress("staff@example.org").channel(NotificationChannel.EMAIL).build());
        em.flush();
        em.clear();
        assertTrue(announcements.findAnnouncement(notice.getId(), 2L).isEmpty());
        assertTrue(announcements.findAnnouncements(2L, FIRST).isEmpty());
        assertTrue(logs.findDeliveryLog(log.getId(), 2L).isEmpty());
        assertTrue(logs.findDeliveryLogs(2L, FIRST).isEmpty());
        var stored = announcements.findAnnouncement(notice.getId(), 1L).orElseThrow();
        assertEquals(Announcement.Status.PROCESSING, stored.getStatus());
        assertEquals("[\"IN_APP\"]", stored.getChannelsJson());
        assertEquals("[]", stored.getAudienceTargetsJson());
        assertNotNull(stored.getPublishedAt());
        assertEquals(DeliveryLog.Status.QUEUED, logs.findDeliveryLog(log.getId(), 1L).orElseThrow().getStatus());
    }

    @Test
    void inboxPageAndCountStayScopedWithConstantStatementCount(@Autowired UserNotificationRepository inbox,
                                                               @Autowired EntityManager em) {
        var timestamp = ZonedDateTime.now();
        var ownedIds = new HashSet<Long>();
        for (int i = 0; i < 5; i++) {
            var item = notification(1L, 10L, false);
            item.setCreatedAt(timestamp);
            ownedIds.add(inbox.save(item).getId());
        }
        inbox.save(notification(2L, 10L, false));
        inbox.save(notification(1L, 11L, false));
        em.flush();
        var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        for (int size : List.of(1, 4)) {
            em.clear();
            long before = stats.getPrepareStatementCount();
            var request = PageRequest.of(0, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
            var page = inbox.findInbox(1L, 10L, false, null, request);
            assertEquals(5, page.getTotalElements());
            assertEquals(size, page.getNumberOfElements());
            long previousId = Long.MAX_VALUE;
            for (var item : page) {
                assertTrue(ownedIds.contains(item.getId()));
                assertEquals("Your role has changed.", item.getMessage());
                assertTrue(item.getId() < previousId);
                previousId = item.getId();
            }
            assertEquals(2, stats.getPrepareStatementCount() - before);
        }
        long before = stats.getPrepareStatementCount();
        assertEquals(5, inbox.countUnread(1L, 10L).unreadCount());
        assertEquals(1, stats.getPrepareStatementCount() - before);
    }

    @Test
    void readUpdatesAreScopedAuditedAndDoNotOverwriteEarlierReadTimes(
            @Autowired UserNotificationRepository inbox, @Autowired EntityManager em) {
        var first = inbox.save(notification(1L, 10L, false));
        var second = inbox.save(notification(1L, 10L, false));
        inbox.save(notification(1L, 10L, false));
        inbox.save(notification(1L, 11L, false));
        inbox.save(notification(2L, 10L, false));
        em.flush();
        em.clear();
        var now = ZonedDateTime.now().withNano(0);
        var later = now.plusMinutes(1);
        var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        assertEquals(0, inbox.markRead(first.getId(), 1L, 11L, now));
        assertEquals(0, inbox.markRead(first.getId(), 2L, 10L, now));
        long before = stats.getPrepareStatementCount();
        assertEquals(1, inbox.markRead(first.getId(), 1L, 10L, now));
        assertEquals(1, stats.getPrepareStatementCount() - before);
        assertEquals(0, inbox.markRead(first.getId(), 1L, 10L, later));
        before = stats.getPrepareStatementCount();
        assertEquals(2, inbox.markAllRead(1L, 10L, later));
        assertEquals(1, stats.getPrepareStatementCount() - before);
        assertEquals(0, inbox.markAllRead(1L, 10L, later));
        var single = inbox.findInboxItem(first.getId(), 1L, 10L).orElseThrow();
        var bulk = inbox.findInboxItem(second.getId(), 1L, 10L).orElseThrow();
        assertEquals(now.toInstant(), single.getReadAt().toInstant());
        assertEquals(later.toInstant(), bulk.getReadAt().toInstant());
        for (var row : List.of(single, bulk)) {
            assertTrue(row.isRead());
            assertEquals(row.getReadAt(), row.getUpdatedAt());
            assertEquals(10L, row.getUpdatedBy());
        }
        assertEquals(0, inbox.countUnread(1L, 10L).unreadCount());
        assertEquals(1, inbox.countUnread(1L, 11L).unreadCount());
        assertEquals(1, inbox.countUnread(2L, 10L).unreadCount());
    }

    @Test
    void announcementAndDeliveryPagesCountOnlyTheirSchoolWithoutPerRowQueries(
            @Autowired AnnouncementRepository announcements, @Autowired DeliveryLogRepository logs,
            @Autowired EntityManager em) {
        var timestamp = ZonedDateTime.now();
        for (Long org : List.of(1L, 1L, 1L, 2L)) {
            var notice = announcements.save(Announcement.builder().organizationId(org)
                    .title("Meeting").message("Staff meeting").category(NotificationCategory.STAFF)
                    .audienceType(AudienceTargetType.ALL_TENANT_USERS).publishedBy(7L).publishedAt(timestamp).build());
            logs.save(DeliveryLog.builder().organizationId(org).createdAt(timestamp)
                    .sourceType(NotificationSourceType.ANNOUNCEMENT).sourceId(notice.getId())
                    .recipientAddress("staff@example.org").channel(NotificationChannel.EMAIL).build());
        }
        em.flush();
        em.clear();
        var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        var request = PageRequest.of(0, 2);
        long before = stats.getPrepareStatementCount();
        var notices = announcements.findAnnouncements(1L, request);
        assertEquals(3, notices.getTotalElements());
        assertTrue(notices.stream().allMatch(a -> a.getOrganizationId().equals(1L)));
        assertTrue(notices.getContent().getFirst().getId() > notices.getContent().getLast().getId());
        assertEquals(2, stats.getPrepareStatementCount() - before);

        before = stats.getPrepareStatementCount();
        var deliveries = logs.findDeliveryLogs(1L, request);
        assertEquals(3, deliveries.getTotalElements());
        assertEquals(notices.stream().map(Announcement::getId).toList(),
                deliveries.stream().map(DeliveryLog::getSourceId).toList());
        assertEquals(2, stats.getPrepareStatementCount() - before);
    }

    @Test
    void oneSettingsRowPerSchool(@Autowired CommunicationSettingsRepository settings) {
        settings.save(settings(1L));
        assertTrue(settings.findSettings(2L).isEmpty());
        settings.save(settings(2L));
        var stored = settings.findSettings(1L).orElseThrow();
        assertTrue(stored.isEmailSyncEnabled());
        assertFalse(stored.isWhatsappSyncEnabled());
        assertFalse(stored.isSmsSyncEnabled());
        assertThrows(DataIntegrityViolationException.class, () -> settings.save(settings(1L)));
    }

    @Test
    void eventRuleKeyIsUniqueWithinSchool(@Autowired EventChannelRuleRepository rules) {
        rules.save(rule(1L));
        assertTrue(rules.findEventRule(2L, EVENT).isEmpty());
        assertTrue(rules.findEventRule(1L, "OTHER").isEmpty());
        rules.save(rule(2L));
        var stored = rules.findEventRule(1L, EVENT).orElseThrow();
        assertTrue(stored.isInAppEnabled());
        assertFalse(stored.isEmailEnabled());
        assertThrows(DataIntegrityViolationException.class, () -> rules.save(rule(1L)));
    }

    @Test
    void idempotencyKeyIsUniqueWithinSchool(@Autowired OutboxJobRepository jobs, @Autowired EntityManager em) {
        OutboxJob first = jobs.save(job(1L));
        assertTrue(jobs.findJobForKey(2L, "publish").isEmpty());
        assertTrue(jobs.findJobForKey(1L, "other").isEmpty());
        assertTrue(jobs.findJob(first.getId(), 2L).isEmpty());
        jobs.save(job(2L));
        em.flush();
        em.clear();
        var stored = jobs.findJobForKey(1L, "publish").orElseThrow();
        assertEquals(first.getId(), jobs.findJob(first.getId(), 1L).orElseThrow().getId());
        assertEquals(first.getId(), stored.getId());
        assertEquals(OutboxJob.Status.PENDING, stored.getStatus());
        assertEquals(3, stored.getMaxAttempts());
        assertNotNull(stored.getNextRetryAt());
        assertThrows(DataIntegrityViolationException.class, () -> jobs.save(job(1L)));
    }

    private UserNotification notification(Long org, Long recipient, boolean read) {
        return UserNotification.builder().organizationId(org).recipientUserId(recipient).read(read)
                .sourceType(NotificationSourceType.SYSTEM_EVENT).eventCode(EVENT).category(NotificationCategory.IAM)
                .title("Role assigned").message("Your role has changed.").build();
    }

    private CommunicationSettings settings(Long org) {
        return CommunicationSettings.builder().organizationId(org).senderDisplayName("School").build();
    }

    private EventChannelRule rule(Long org) {
        return EventChannelRule.builder().organizationId(org).eventCode(EVENT).build();
    }

    private OutboxJob job(Long org) {
        return OutboxJob.builder().organizationId(org).jobType(OutboxJob.Type.FANOUT_ANNOUNCEMENT)
                .idempotencyKey("publish").payloadJson("{}").build();
    }
}
