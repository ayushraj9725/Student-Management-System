package com.student.management.communication.service;

import ch.qos.logback.classic.Level;
import com.student.management.communication.api.AudienceSpec;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationRequest;
import com.student.management.communication.service.impl.NotificationDispatchServiceImpl;
import com.student.management.shared.LogCapture;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationDispatchServiceTest {
    private final EventEnqueueService enqueuer = mock(EventEnqueueService.class);
    private final NotificationDispatchServiceImpl port = new NotificationDispatchServiceImpl(enqueuer);

    private NotificationRequest request() {
        return NotificationRequest.builder().organizationId(7L).eventCode("IAM_ROLE_ASSIGNED")
                .audience(AudienceSpec.singleUser(5L)).category(NotificationCategory.IAM)
                .title("secret-title").message("secret-message").idempotencyKey("k").build();
    }

    @Test
    void queuesTheEventWithoutExposingItsContent() {
        try (var logs = new LogCapture(NotificationDispatchServiceImpl.class)) {
            port.dispatch(request());
            verify(enqueuer).enqueue(any());
            assertTrue(logs.list.stream().noneMatch(e -> e.getFormattedMessage().contains("secret-")));
        }
    }

    @Test
    void neverPropagatesAFailureToTheBusinessCaller() {
        doThrow(new DataAccessResourceFailureException("jdbc:secret-connection")).when(enqueuer).enqueue(any());
        try (var logs = new LogCapture(NotificationDispatchServiceImpl.class)) {
            assertDoesNotThrow(() -> port.dispatch(request()));
            assertEquals(1, logs.messages(Level.ERROR).size());
            assertTrue(logs.messages(Level.ERROR).getFirst().contains("DataAccessResourceFailureException"));
            assertTrue(logs.list.stream().noneMatch(e -> e.getFormattedMessage().contains("secret-")
                    || e.getThrowableProxy() != null));
        }
    }

    @Test
    void ignoresANullRequestWithAnErrorLog() {
        try (var logs = new LogCapture(NotificationDispatchServiceImpl.class)) {
            assertDoesNotThrow(() -> port.dispatch(null));
            assertEquals(1, logs.messages(Level.ERROR).size());
        }
        verifyNoInteractions(enqueuer);
    }
}
