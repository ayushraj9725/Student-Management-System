package com.student.management.iam.service.impl;

import com.student.management.communication.api.AudienceSpec;
import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.api.NotificationDispatchPort;
import com.student.management.communication.api.NotificationPriority;
import com.student.management.communication.api.NotificationRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Tells the affected staff member about access changes. A notification problem must never break the IAM
 * change itself, so every failure is logged and swallowed here.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IamNotifier {
    private final NotificationDispatchPort dispatch;

    public void roleAssigned(Long organizationId, Long userId, String roleName) {
        send(organizationId, userId, "IAM_ROLE_ASSIGNED", "New role assigned",
                "You have been given the role '" + roleName + "'.");
    }

    public void groupAssigned(Long organizationId, Long userId, String groupName) {
        send(organizationId, userId, "IAM_ROLE_ASSIGNED", "Added to a group",
                "You have been added to the group '" + groupName + "'.");
    }

    public void accountApproved(Long organizationId, Long userId) {
        send(organizationId, userId, "IAM_MEMBERSHIP_STATUS_CHANGED", "Account approved",
                "Your account has been approved. You can now use your school workspace.");
    }

    public void accountReactivated(Long organizationId, Long userId) {
        send(organizationId, userId, "IAM_MEMBERSHIP_STATUS_CHANGED", "Account reactivated",
                "Your account has been reactivated. You can use your school workspace again.");
    }

    /** In-app only: a new account already receives its own invitation email from IAM. */
    public void staffWelcome(Long organizationId, Long userId, String schoolName) {
        send(organizationId, userId, "IAM_MEMBERSHIP_STATUS_CHANGED", "Welcome",
                "Your account in " + schoolName + " is ready.", false);
    }

    private void send(Long organizationId, Long userId, String eventCode, String title, String message) {
        send(organizationId, userId, eventCode, title, message, true);
    }

    private void send(Long organizationId, Long userId, String eventCode, String title, String message,
                      boolean email) {
        try {
            dispatch.dispatch(NotificationRequest.builder()
                    .organizationId(organizationId).eventCode(eventCode).audience(AudienceSpec.singleUser(userId))
                    .category(NotificationCategory.IAM).priority(NotificationPriority.NORMAL)
                    .title(title).message(message).idempotencyKey("iam-" + UUID.randomUUID())
                    .syncExternal(email).build());
        } catch (RuntimeException ex) {
            log.error("operation=iam_notify outcome=failed eventCode={} organizationId={} exception={}",
                    eventCode, organizationId, ex.getClass().getSimpleName());
        }
    }
}
