package com.student.management.communication;

import com.student.management.communication.api.*;
import com.student.management.communication.catalog.CommunicationEventCatalog;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class NotificationContractTest {
    private NotificationRequest.NotificationRequestBuilder request() {
        return NotificationRequest.builder().organizationId(7L).eventCode("IAM_ROLE_ASSIGNED")
                .audience(AudienceSpec.singleUser(15L)).category(NotificationCategory.IAM)
                .title("New role").message("You are now a coordinator.")
                .actionUrl("/school/dashboard").idempotencyKey("role-15-42");
    }

    @Test
    void dispatchContractAcceptsAllCatalogEventsAndDefaultsToInApp() {
        List<NotificationRequest> received = new ArrayList<>();
        NotificationDispatchPort port = received::add;
        Set<String> inAppOnly = Set.of("STUDENT_STATUS_UPDATED", "ACADEMIC_TIMETABLE_PUBLISHED",
                "EXAM_SCHEDULE_PUBLISHED");
        for (CommunicationEventCatalog event : CommunicationEventCatalog.values()) {
            assertFalse(event.getModuleCode().isBlank());
            assertFalse(event.getDescription().isBlank());
            assertEquals(!inAppOnly.contains(event.name()), event.isEmailEnabledByDefault());
            port.dispatch(request().eventCode(event.name()).build());
        }
        assertEquals(17, received.size());
        for (NotificationRequest notification : received) {
            assertEquals(7L, notification.organizationId());
            assertEquals(List.of(15L), notification.audience().targetIds());
            assertEquals(NotificationPriority.NORMAL, notification.priority());
            assertFalse(notification.syncExternal());
        }
        assertTrue(request().syncExternal(true).priority(NotificationPriority.URGENT).build().syncExternal());
    }

    @Test
    void rejectsInvalidTenantEventContentAndKeys() {
        assertThrows(IllegalArgumentException.class, () -> request().organizationId(null).build());
        assertThrows(IllegalArgumentException.class, () -> request().organizationId(0L).build());
        assertThrows(IllegalArgumentException.class, () -> request().eventCode("UNKNOWN").build());
        assertThrows(IllegalArgumentException.class, () -> request().eventCode(null).build());
        assertThrows(NullPointerException.class, () -> request().audience(null).build());
        assertThrows(NullPointerException.class, () -> request().category(null).build());
        assertThrows(IllegalArgumentException.class, () -> request().title(" ").build());
        assertThrows(IllegalArgumentException.class, () -> request().message(null).build());
        assertThrows(IllegalArgumentException.class, () -> request().idempotencyKey("").build());
        assertThrows(IllegalArgumentException.class, () -> request().title("a".repeat(201)).build());
        assertThrows(IllegalArgumentException.class, () -> request().message("a".repeat(5001)).build());
        assertThrows(IllegalArgumentException.class, () -> request().idempotencyKey("a".repeat(151)).build());
        assertDoesNotThrow(() -> request().title("a".repeat(200)).message("a".repeat(5000))
                .idempotencyKey("a".repeat(150)).actionUrl(null).build());
        for (String path : List.of("https://example.org", "//example.org", "/\\example.org", "/a\nb", "/".repeat(501))) {
            assertThrows(IllegalArgumentException.class, () -> request().actionUrl(path).build());
        }
    }

    @Test
    void audienceIsImmutableAndDeduplicatedInSelectionOrder() {
        List<Long> ids = new ArrayList<>(List.of(3L, 2L, 3L));
        AudienceSpec groups = AudienceSpec.schoolGroups(ids);
        assertEquals(AudienceTargetType.SCHOOL_GROUPS, groups.targetType());
        assertEquals(AudienceTargetType.ROLES, AudienceSpec.roles(ids).targetType());
        assertEquals(AudienceTargetType.INDIVIDUAL_USERS, AudienceSpec.individualUsers(ids).targetType());
        ids.clear();
        assertEquals(List.of(3L, 2L), groups.targetIds());
        assertThrows(UnsupportedOperationException.class, () -> groups.targetIds().clear());
        assertTrue(AudienceSpec.allTenantUsers().targetIds().isEmpty());
    }

    @Test
    void noInvalidSelectionCanBecomeABroadcast() {
        assertThrows(IllegalArgumentException.class, () -> AudienceSpec.schoolGroups(null));
        assertThrows(IllegalArgumentException.class, () -> AudienceSpec.roles(List.of()));
        assertThrows(IllegalArgumentException.class, () -> AudienceSpec.singleUser(0L));
        assertThrows(IllegalArgumentException.class, () -> AudienceSpec.individualUsers(Arrays.asList(1L, null)));
        assertThrows(IllegalArgumentException.class, () -> AudienceSpec.individualUsers(List.of(-1L, 1L)));
        assertThrows(IllegalArgumentException.class, () -> new AudienceSpec(AudienceTargetType.ALL_TENANT_USERS, List.of(1L)));
    }
}
