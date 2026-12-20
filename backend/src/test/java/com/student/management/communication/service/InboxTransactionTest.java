package com.student.management.communication.service;

import ch.qos.logback.classic.Level;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.dto.request.InboxQuery;
import com.student.management.communication.entity.UserNotification;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.communication.repository.UserNotificationRepository;
import com.student.management.communication.service.impl.InboxServiceImpl;
import com.student.management.shared.LogCapture;
import com.student.management.shared.context.TenantContext;
import com.student.management.shared.context.TenantContextHolder;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("h2")
class InboxTransactionTest {
    private final TenantContext owner = new TenantContext(71L, 8081L, 1L, "school", "STAFF", false, false, true);
    private TransactionTemplate transactions;
    private Long first;
    private Long second;

    @BeforeEach
    void setUp(@Autowired PlatformTransactionManager manager, @Autowired UserNotificationRepository inbox) {
        transactions = new TransactionTemplate(manager);
        TenantContextHolder.setContext(owner);
        transactions.executeWithoutResult(tx -> {
            first = inbox.save(notification()).getId();
            second = inbox.save(notification()).getId();
        });
    }

    private UserNotification notification() {
        return UserNotification.builder().organizationId(owner.organizationId()).recipientUserId(owner.userId())
                .sourceType(NotificationSourceType.SYSTEM_EVENT).category(NotificationCategory.IAM)
                .title("private-title").message("private-message").build();
    }

    @AfterEach
    void clear(@Autowired UserNotificationRepository inbox, @Autowired EntityManager em) {
        try {
            transactions.executeWithoutResult(tx -> {
                inbox.findInboxItem(first, owner.organizationId(), owner.userId()).ifPresent(em::remove);
                inbox.findInboxItem(second, owner.organizationId(), owner.userId()).ifPresent(em::remove);
            });
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Test
    void onlyCommittedChangesProduceInfoAndReadsNeverLogContent(@Autowired InboxService service) {
        try (var logs = new LogCapture(InboxServiceImpl.class)) {
            transactions.executeWithoutResult(tx -> {
                service.markRead("school", first);
                assertEquals(1, service.markAllRead("school").markedCount());
                assertTrue(logs.messages(Level.INFO).isEmpty());
                tx.setRollbackOnly();
            });
            assertEquals(2, service.getUnreadCount("school").unreadCount());
            assertEquals(2, service.getInbox("school", InboxQuery.builder().build()).content().size());
            assertTrue(logs.messages(Level.INFO).isEmpty());
            var read = service.markRead("school", first);
            assertEquals(read.readAt().toInstant(), service.markRead("school", first).readAt().toInstant());
            assertEquals(1, service.markAllRead("school").markedCount());
            assertEquals(0, service.markAllRead("school").markedCount());
            assertEquals(2, logs.messages(Level.INFO).size());
            assertTrue(logs.messages(Level.INFO).getFirst().contains("notificationId=" + first));
            assertTrue(logs.messages(Level.INFO).getLast().contains("markedCount=1"));
            assertEquals(2, logs.messages(Level.DEBUG).stream().filter(m -> m.contains("outcome=unchanged")).count());
            assertTrue(logs.messages(Level.DEBUG).stream().anyMatch(m -> m.contains("operation=inbox.count")));
            assertTrue(logs.messages(Level.DEBUG).stream().anyMatch(m -> m.contains("operation=inbox.list")));
            assertTrue(logs.list.stream().noneMatch(e -> e.getFormattedMessage().contains("private-")));
        }
    }

    @Test
    void simultaneousReadsPreserveOneTimestampAndBulkAudit(@Autowired InboxService service,
                                                            @Autowired UserNotificationRepository inbox) throws Exception {
        var barrier = new CyclicBarrier(3);
        try (var pool = Executors.newFixedThreadPool(3); var logs = new LogCapture(InboxServiceImpl.class)) {
            var a = pool.submit(() -> concurrentRead(service, barrier));
            var b = pool.submit(() -> concurrentRead(service, barrier));
            var bulk = pool.submit(() -> {
                TenantContextHolder.setContext(owner);
                try {
                    barrier.await(10, TimeUnit.SECONDS);
                    return service.markAllRead("school").markedCount();
                } finally {
                    TenantContextHolder.clear();
                }
            });
            var timestamp = a.get(15, TimeUnit.SECONDS);
            assertEquals(timestamp, b.get(15, TimeUnit.SECONDS));
            int marked = bulk.get(15, TimeUnit.SECONDS);
            assertTrue(marked == 1 || marked == 2);
            assertEquals(3 - marked, logs.messages(Level.INFO).size());
            assertEquals(0, service.getUnreadCount("school").unreadCount());
            var item = inbox.findInboxItem(first, owner.organizationId(), owner.userId()).orElseThrow();
            assertEquals(timestamp, item.getReadAt().toInstant());
            assertEquals(owner.userId(), item.getUpdatedBy());
            assertEquals(owner.userId(), inbox.findInboxItem(second, owner.organizationId(), owner.userId())
                    .orElseThrow().getUpdatedBy());
        }
    }

    private java.time.Instant concurrentRead(InboxService service, CyclicBarrier barrier) throws Exception {
        TenantContextHolder.setContext(owner);
        try {
            barrier.await(10, TimeUnit.SECONDS);
            return service.markRead("school", first).readAt().toInstant();
        } finally {
            TenantContextHolder.clear();
        }
    }
}
