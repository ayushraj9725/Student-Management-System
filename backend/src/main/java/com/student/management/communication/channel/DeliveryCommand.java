package com.student.management.communication.channel;

import com.student.management.communication.audience.AudienceRecipient;

import java.util.Map;
import java.util.Objects;

/**
 * One message to one recipient of one school. Variables feed the template allowlist
 * ({@code schoolName} is always supplied by the school, never by the sender).
 */
public record DeliveryCommand(
        Long organizationId,
        String schoolName,
        AudienceRecipient recipient,
        String subjectTemplate,
        String bodyTemplate,
        Map<String, String> variables,
        String replyTo
) {
    public DeliveryCommand {
        Objects.requireNonNull(organizationId, "organizationId must not be null");
        Objects.requireNonNull(recipient, "recipient must not be null");
        variables = variables == null ? Map.of() : Map.copyOf(variables);
        replyTo = replyTo == null || replyTo.isBlank() ? null : replyTo.trim();
    }

    /** Without a school reply-to address: replies go to the platform address. */
    public DeliveryCommand(Long organizationId, String schoolName, AudienceRecipient recipient,
                           String subjectTemplate, String bodyTemplate, Map<String, String> variables) {
        this(organizationId, schoolName, recipient, subjectTemplate, bodyTemplate, variables, null);
    }
}
