package com.student.management.communication.service;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.entity.CommunicationTemplate;
import com.student.management.communication.repository.CommunicationTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;

/**
 * Picks the wording to use for one school: the school's own active template, else the platform
 * default, else a built-in fallback so a deleted or missing template can never block a message.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EffectiveTemplateService {
    public record Effective(String subject, String body, boolean customized) {}

    private static final Effective IN_APP_FALLBACK = new Effective("{{title}}", "{{message}}", false);
    private static final Effective EMAIL_FALLBACK =
            new Effective("[{{schoolName}}] {{title}}", "Hello {{recipientName}},\n\n{{message}}", false);

    private final CommunicationTemplateRepository templates;

    public Effective resolve(Long organizationId, String templateKey, NotificationChannel channel) {
        if (organizationId == null || organizationId <= 0) {
            throw new IllegalArgumentException("organizationId must be positive");
        }
        return templates.findEffectiveCandidates(organizationId, templateKey, channel).stream()
                .max(Comparator.comparing((CommunicationTemplate t) -> t.getOrganizationId() != null))
                .map(t -> new Effective(t.getSubjectTemplate() == null ? "" : t.getSubjectTemplate(),
                        t.getBodyTemplate(), t.getOrganizationId() != null))
                .orElse(channel == NotificationChannel.EMAIL ? EMAIL_FALLBACK : IN_APP_FALLBACK);
    }
}
