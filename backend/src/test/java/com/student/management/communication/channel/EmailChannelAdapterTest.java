package com.student.management.communication.channel;

import ch.qos.logback.classic.Level;
import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.audience.AudienceRecipient;
import com.student.management.communication.entity.DeliveryLog;
import com.student.management.communication.service.impl.TemplateRendererServiceImpl;
import com.student.management.iam.api.EmailSendOutcome;
import com.student.management.iam.service.EmailNotificationService;
import com.student.management.shared.LogCapture;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class EmailChannelAdapterTest {
    private static final String ADDRESS = "asha@school.example";
    private final EmailNotificationService service = mock(EmailNotificationService.class);
    private final EmailChannelAdapter adapter = new EmailChannelAdapter(service, new TemplateRendererServiceImpl());

    private DeliveryCommand command(String email) {
        return new DeliveryCommand(7L, "Delhi <Public>", new AudienceRecipient(5L, "Asha", email),
                "[{{schoolName}}] {{title}}", "Hello {{recipientName}},\n{{message}}",
                Map.of("title", "Fees", "message", "Pay by <Friday>"));
    }

    @Test
    void sendsRenderedBrandedMessageAndReportsSent() {
        when(service.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.SENT);
        var result = adapter.send(command("  " + ADDRESS + " "));
        assertEquals(NotificationChannel.EMAIL, adapter.channel());
        assertEquals(DeliveryLog.Status.SENT, result.status());
        assertFalse(result.retryable());
        var html = ArgumentCaptor.forClass(String.class);
        var plain = ArgumentCaptor.forClass(String.class);
        verify(service).sendEmail(eq(ADDRESS), eq("[Delhi <Public>] Fees"), plain.capture(), html.capture());
        assertEquals("Hello Asha,\nPay by <Friday>", plain.getValue());
        assertEquals("<div>Hello Asha,<br>Pay by &lt;Friday&gt;</div>", html.getValue());
    }

    @Test
    void schoolReplyToIsUsedWhenSetAndPlatformDefaultOtherwise() {
        when(service.sendEmail(anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.SENT);
        when(service.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.SENT);
        var recipient = new AudienceRecipient(5L, "Asha", ADDRESS);
        assertEquals(DeliveryLog.Status.SENT, adapter.send(new DeliveryCommand(7L, "S", recipient, "Sub", "Body",
                Map.of(), " office@dps.edu ")).status());
        verify(service).sendEmail(eq(ADDRESS), anyString(), anyString(), anyString(), eq("office@dps.edu"));
        adapter.send(new DeliveryCommand(7L, "S", recipient, "Sub", "Body", Map.of(), "  "));
        verify(service).sendEmail(eq(ADDRESS), anyString(), anyString(), anyString());
    }

    @Test
    void mapsRealProviderOutcomesInsteadOfClaimingSuccess() {
        when(service.sendEmail(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(EmailSendOutcome.NOT_CONFIGURED, EmailSendOutcome.FAILED)
                .thenThrow(new IllegalStateException("provider said " + ADDRESS));
        var skipped = adapter.send(command(ADDRESS));
        assertEquals(DeliveryLog.Status.SKIPPED, skipped.status());
        assertEquals("PROVIDER_NOT_CONFIGURED", skipped.errorCode());
        assertFalse(skipped.retryable());
        var failed = adapter.send(command(ADDRESS));
        assertEquals(DeliveryLog.Status.FAILED, failed.status());
        assertTrue(failed.retryable());
        try (var logs = new LogCapture(EmailChannelAdapter.class)) {
            var thrown = adapter.send(command(ADDRESS));
            assertEquals(DeliveryLog.Status.FAILED, thrown.status());
            assertEquals("PROVIDER_ERROR", thrown.errorCode());
            assertFalse(thrown.errorCode().contains(ADDRESS));
            assertEquals(1, logs.messages(Level.ERROR).size());
            assertTrue(logs.list.stream().noneMatch(e -> e.getFormattedMessage().contains(ADDRESS)
                    || e.getThrowableProxy() != null));
        }
    }

    @Test
    void skipsMissingOrUnsafeAddressesWithoutCallingTheProvider() {
        for (String bad : new String[]{null, "", "  ", "nobody", "@x.example", "a@", "a@b@c", "a b@c.example",
                "a@c.example,b@c.example", "a@c.example\r\nBcc: x@y.example", "<a@c.example>", "a".repeat(200) + "@c.example"}) {
            var result = adapter.send(command(bad));
            assertEquals(DeliveryLog.Status.SKIPPED, result.status(), String.valueOf(bad));
            assertEquals("NO_VALID_EMAIL", result.errorCode());
        }
        verifyNoInteractions(service);
    }

    @Test
    void emptySubjectFailsWithoutSending() {
        var blank = new DeliveryCommand(7L, "School", new AudienceRecipient(5L, "Asha", ADDRESS),
                "{{unknown}}", "Body", Map.of());
        assertEquals("EMPTY_SUBJECT", adapter.send(blank).errorCode());
        verifyNoInteractions(service);
    }

    @Test
    void neverLogsAddressesOrContent() {
        when(service.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.SENT);
        try (var logs = new LogCapture(EmailChannelAdapter.class)) {
            adapter.send(command(ADDRESS));
            adapter.send(command("bad"));
            assertFalse(logs.list.isEmpty());
            assertTrue(logs.list.stream().noneMatch(e -> e.getFormattedMessage().contains(ADDRESS)
                    || e.getFormattedMessage().contains("Pay by")));
        }
    }

    @Test
    void neverRunsMoreThanTenSendsAtOnce() throws Exception {
        var running = new AtomicInteger();
        var peak = new AtomicInteger();
        when(service.sendEmail(anyString(), anyString(), anyString(), anyString())).thenAnswer(call -> {
            peak.accumulateAndGet(running.incrementAndGet(), Math::max);
            Thread.sleep(25);
            running.decrementAndGet();
            return EmailSendOutcome.SENT;
        });
        var results = new ArrayList<DeliveryResult>();
        try (var pool = Executors.newFixedThreadPool(40)) {
            var futures = new ArrayList<java.util.concurrent.Future<DeliveryResult>>();
            for (int i = 0; i < 80; i++) futures.add(pool.submit(() -> adapter.send(command(ADDRESS))));
            for (var f : futures) results.add(f.get(30, TimeUnit.SECONDS));
        }
        assertEquals(80, results.stream().filter(r -> r.status() == DeliveryLog.Status.SENT).count());
        assertEquals(EmailChannelAdapter.MAX_CONCURRENT_SENDS, peak.get());
    }

    @Test
    void saturatedAdapterFailsRetryablyAndFreesPermitsAfterwards() throws Exception {
        var tight = new EmailChannelAdapter(service, new TemplateRendererServiceImpl(), 1, 50);
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        when(service.sendEmail(anyString(), anyString(), anyString(), anyString())).thenAnswer(call -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return EmailSendOutcome.SENT;
        }).thenReturn(EmailSendOutcome.SENT);
        try (var pool = Executors.newSingleThreadExecutor()) {
            var first = pool.submit(() -> tight.send(command(ADDRESS)));
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            var limited = tight.send(command(ADDRESS));
            assertEquals("RATE_LIMITED", limited.errorCode());
            assertTrue(limited.retryable());
            release.countDown();
            assertEquals(DeliveryLog.Status.SENT, first.get(5, TimeUnit.SECONDS).status());
        }
        assertEquals(DeliveryLog.Status.SENT, tight.send(command(ADDRESS)).status());
    }
}
