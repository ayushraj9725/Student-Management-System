package com.student.management.communication.config;

import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.catalog.CommunicationEventCatalog;
import com.student.management.communication.entity.CommunicationTemplate;
import com.student.management.communication.repository.CommunicationTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class CommunicationTemplateSync implements ApplicationRunner {
    private final CommunicationTemplateRepository templates;

    private record TemplateKey(String code, NotificationChannel channel) {}

    @Override
    public void run(ApplicationArguments args) {
        log.info("operation=template_sync outcome=started");
        try {
            synchronizeDefaults();
        } catch (RuntimeException ex) {
            log.error("operation=template_sync outcome=failed exception={}", ex.getClass().getSimpleName());
            throw ex;
        }
    }

    private void synchronizeDefaults() {
        List<CommunicationTemplate> missing = missingDefaults();
        if (missing.isEmpty()) {
            log.debug("operation=template_sync outcome=unchanged");
            return;
        }

        try {
            templates.saveAll(missing);
            log.info("operation=template_sync outcome=created count={}", missing.size());
        } catch (DataIntegrityViolationException conflict) {
            // A concurrent instance may have committed the same set before this transaction.
            if (!missingDefaults().isEmpty()) throw conflict;
            log.warn("operation=template_sync outcome=concurrent_sync_resolved");
        }
    }

    private List<CommunicationTemplate> missingDefaults() {
        Set<TemplateKey> existing = new HashSet<>();
        for (CommunicationTemplate template : templates.findPlatformDefaults()) {
            existing.add(new TemplateKey(template.getTemplateKey(), template.getChannel()));
        }

        List<CommunicationTemplate> missing = new ArrayList<>();
        for (CommunicationEventCatalog event : CommunicationEventCatalog.values()) {
            addDefaults(existing, missing, event.name(), event.getDescription());
        }
        addDefaults(existing, missing, "GENERAL_ANNOUNCEMENT", "{{title}}");
        return missing;
    }

    private void addDefaults(Set<TemplateKey> existing, List<CommunicationTemplate> missing,
                             String code, String subject) {
        for (NotificationChannel channel : List.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL)) {
            if (existing.contains(new TemplateKey(code, channel))) continue;
            boolean email = channel == NotificationChannel.EMAIL;
            missing.add(CommunicationTemplate.builder()
                    .templateKey(code)
                    .channel(channel)
                    .subjectTemplate(email ? "[{{schoolName}}] " + subject : subject)
                    .bodyTemplate(email ? "Hello {{recipientName}},\n\n{{message}}" : "{{message}}")
                    .build());
        }
    }
}
