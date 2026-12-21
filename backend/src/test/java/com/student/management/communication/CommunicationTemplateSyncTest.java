package com.student.management.communication;

import ch.qos.logback.classic.Level;
import com.student.management.communication.api.NotificationChannel;
import com.student.management.communication.catalog.CommunicationEventCatalog;
import com.student.management.communication.config.CommunicationTemplateSync;
import com.student.management.communication.entity.CommunicationTemplate;
import com.student.management.communication.repository.CommunicationTemplateRepository;
import com.student.management.shared.LogCapture;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.student.management.communication.api.NotificationChannel.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("h2")
class CommunicationTemplateSyncTest {
    private static final String KEY = "IAM_ROLE_ASSIGNED";
    private static final DefaultApplicationArguments ARGS = new DefaultApplicationArguments();

    @Test
    void repeatedStartupPreservesExistingDefaultsAndOverrides(@Autowired CommunicationTemplateRepository templates,
                                                               @Autowired EntityManager em) {
        var sync = new CommunicationTemplateSync(templates);
        templates.save(template(null, "Platform text"));
        templates.save(template(8L, "School text"));
        try (var logs = new LogCapture(CommunicationTemplateSync.class)) {
            sync.run(ARGS);
            assertTrue(logs.messages(Level.INFO).stream().anyMatch(m -> m.contains("outcome=created count=35")));
        }
        var initialIds = templates.findPlatformDefaults().stream().map(CommunicationTemplate::getId).toList();
        em.flush();
        em.clear();
        var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long before = stats.getPrepareStatementCount();
        try (var logs = new LogCapture(CommunicationTemplateSync.class)) {
            sync.run(ARGS);
            assertTrue(logs.messages(Level.DEBUG).stream().anyMatch(m -> m.contains("outcome=unchanged")));
        }
        assertEquals(1, stats.getPrepareStatementCount() - before);
        var defaults = templates.findPlatformDefaults();
        assertEquals(36, defaults.size());
        assertTrue(defaults.stream().allMatch(t -> initialIds.contains(t.getId()) && t.isActive()
                && !t.getBodyTemplate().isBlank()));
        for (var event : CommunicationEventCatalog.values()) {
            assertEquals(Set.of(IN_APP, EMAIL), channels(defaults, event.name()));
        }
        assertEquals(Set.of(IN_APP, EMAIL), channels(defaults, "GENERAL_ANNOUNCEMENT"));
        assertTrue(defaults.stream().anyMatch(t -> t.getBodyTemplate().equals("Platform text")));
        assertEquals("School text", templates.findOverride(8L, KEY, EMAIL).orElseThrow().getBodyTemplate());
        assertTrue(templates.findOverride(8L, KEY, IN_APP).isEmpty());
        assertTrue(templates.findOverride(8L, "GENERAL_ANNOUNCEMENT", EMAIL).isEmpty());
        assertTrue(templates.findOverride(9L, KEY, EMAIL).isEmpty());
        assertTrue(templates.findOverride(null, KEY, EMAIL).isEmpty());
    }

    @Test
    void templateKeyIsUniquePerSchoolAndChannel(@Autowired CommunicationTemplateRepository templates) {
        templates.save(template(8L, "One"));
        templates.save(template(9L, "Two"));
        assertThrows(DataIntegrityViolationException.class, () -> templates.save(template(8L, "Duplicate")));
    }

    @Test
    void seedConflictIsOnlyIgnoredWhenAnotherInstanceCompletedTheCatalog() {
        var templates = mock(CommunicationTemplateRepository.class);
        var sync = new CommunicationTemplateSync(templates);
        var error = new DataIntegrityViolationException("constraint");
        when(templates.saveAll(any())).thenThrow(error).thenAnswer(invocation -> {
            List<CommunicationTemplate> concurrent = invocation.getArgument(0);
            when(templates.findPlatformDefaults()).thenReturn(concurrent);
            throw error;
        });
        try (var logs = new LogCapture(CommunicationTemplateSync.class)) {
            assertSame(error, assertThrows(DataIntegrityViolationException.class, () -> sync.run(ARGS)));
            assertDoesNotThrow(() -> sync.run(ARGS));
            assertEquals(1, logs.messages(Level.ERROR).size());
            assertEquals(1, logs.messages(Level.WARN).size());
            assertTrue(logs.messages(Level.WARN).getFirst().contains("concurrent_sync_resolved"));
            assertTrue(logs.list.stream().noneMatch(e -> e.getFormattedMessage().contains("constraint")
                    || e.getThrowableProxy() != null));
        }
    }

    private Set<NotificationChannel> channels(List<CommunicationTemplate> defaults, String code) {
        return defaults.stream().filter(t -> code.equals(t.getTemplateKey()))
                .map(CommunicationTemplate::getChannel).collect(Collectors.toSet());
    }

    private CommunicationTemplate template(Long org, String body) {
        return CommunicationTemplate.builder().organizationId(org).templateKey(KEY)
                .channel(EMAIL).bodyTemplate(body).build();
    }
}
