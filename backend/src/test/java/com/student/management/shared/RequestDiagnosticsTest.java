package com.student.management.shared;

import ch.qos.logback.classic.Level;
import com.student.management.communication.controller.InboxController;
import com.student.management.communication.service.InboxService;
import com.student.management.config.AsyncConcurrencyConfig.TenantContextTaskDecorator;
import com.student.management.exception.ApiErrorWriter;
import com.student.management.exception.GlobalExceptionHandler;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.repository.MembershipRepository;
import com.student.management.iam.security.jwt.JwtTokenProvider;
import com.student.management.platform.repository.OrganizationRepository;
import com.student.management.shared.context.TenantContext;
import com.student.management.shared.context.TenantContextHolder;
import com.student.management.shared.filter.RequestIdFilter;
import com.student.management.shared.filter.TenantContextFilter;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RequestDiagnosticsTest {
    private static final String PATH = "/api/v1/alpha/notifications";
    private static final String PRIVATE = "private-input-123";
    private final InboxService service = mock(InboxService.class);

    @AfterEach
    void clear() {
        MDC.clear();
        TenantContextHolder.clear();
    }

    @Test
    void membershipFailureStopsProcessingAndCorrelatesOneSanitizedDatabaseError() throws Exception {
        var jwt = mock(JwtTokenProvider.class);
        var claims = mock(Claims.class);
        when(jwt.validateToken(PRIVATE)).thenReturn(true);
        when(jwt.getClaims(PRIVATE)).thenReturn(claims);
        when(claims.get("userId")).thenReturn(7L);
        when(claims.get("org_id")).thenReturn(3L);
        when(claims.get("org_id", Long.class)).thenReturn(3L);
        var organizations = mock(OrganizationRepository.class);
        var org = mock(OrganizationRepository.TenantSummary.class);
        when(org.getId()).thenReturn(3L);
        when(organizations.findTenantSummary(3L)).thenReturn(Optional.of(org));
        var memberships = mock(MembershipRepository.class);
        when(memberships.findByUserIdAndOrganizationId(7L, 3L))
                .thenThrow(new DataAccessResourceFailureException(PRIVATE));
        var tenant = new TenantContextFilter(organizations, memberships, jwt, new ApiErrorWriter(new JsonMapper()));
        var mvc = MockMvcBuilders.standaloneSetup(new InboxController(service))
                .addFilters(new RequestIdFilter(), tenant).build();
        TenantContextHolder.setTenantId(42L);
        try (var logs = new LogCapture(ApiErrorWriter.class)) {
            var response = mvc.perform(get(PATH).header("Authorization", "Bearer " + PRIVATE))
                    .andExpect(status().isInternalServerError()).andExpect(jsonPath("$.status").value(500))
                    .andExpect(jsonPath("$.timestamp").isNotEmpty()).andExpect(jsonPath("$.error").value("Database Error"))
                    .andReturn().getResponse();
            assertFalse(response.getContentAsString().contains(PRIVATE));
            assertEquals(1, logs.messages(Level.ERROR).size());
            assertTrue(logs.messages(Level.ERROR).getFirst().contains("operation=tenant_resolution"));
            assertTrue(logs.messages(Level.ERROR).getFirst().contains("organizationId=3 userId=7"));
            assertFalse(logs.messages(Level.ERROR).getFirst().contains(PRIVATE));
            assertNull(logs.list.getFirst().getThrowableProxy());
            assertNotNull(response.getHeader("X-Request-ID"));
            assertEquals(response.getHeader("X-Request-ID"), logs.list.getFirst().getMDCPropertyMap().get("requestId"));
        }
        verifyNoInteractions(service);
        assertNull(TenantContextHolder.getContext());
        assertNull(MDC.get("requestId"));
        assertNull(MDC.get("organizationId"));
        assertNull(MDC.get("userId"));
    }

    @Test
    void controllerFailuresAreClassifiedOnceWithoutLeakingValues() throws Exception {
        when(service.getUnreadCount("alpha")).thenThrow(new IllegalStateException(PRIVATE))
                .thenThrow(new DataAccessResourceFailureException(PRIVATE))
                .thenThrow(new DataIntegrityViolationException(PRIVATE));
        when(service.markRead("alpha", 2L)).thenThrow(new ResourceNotFoundException("Notification not found."));
        var mvc = MockMvcBuilders.standaloneSetup(new InboxController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).addFilters(new RequestIdFilter()).build();
        try (var failures = new LogCapture(ApiErrorWriter.class); var advice = new LogCapture(GlobalExceptionHandler.class)) {
            for (int statusCode : new int[]{500, 500, 409}) {
                var response = mvc.perform(get(PATH + "/unread-count")).andExpect(status().is(statusCode))
                        .andExpect(jsonPath("$.status").value(statusCode)).andReturn().getResponse();
                assertFalse(response.getContentAsString().contains(PRIVATE));
            }
            mvc.perform(patch(PATH + "/2/read")).andExpect(status().isNotFound());
            mvc.perform(patch(PATH + "/" + PRIVATE + "/read")).andExpect(status().isBadRequest());
            assertEquals(2, failures.messages(Level.ERROR).size());
            assertTrue(failures.messages(Level.ERROR).stream().allMatch(m -> m.contains("InboxController.getUnreadCount")));
            assertTrue(failures.messages(Level.ERROR).getFirst().contains("category=internal"));
            assertTrue(failures.messages(Level.ERROR).getLast().contains("category=database"));
            assertEquals(2, advice.messages(Level.WARN).size());
            assertTrue(advice.messages(Level.DEBUG).stream().anyMatch(s -> s.contains("parameter=id")));
            for (var logs : new LogCapture[]{failures, advice}) {
                assertTrue(logs.list.stream().noneMatch(e -> e.getFormattedMessage().contains(PRIVATE)
                        || e.getThrowableProxy() != null));
            }
        }
    }

    @Test
    void asyncContextIsScopedToTaskEvenOnFailureAndCallerRuns() throws Exception {
        var caller = new TenantContext(7L, 3L, 5L, "alpha", "STAFF", false, false, true);
        TenantContextHolder.setContext(caller);
        MDC.put("requestId", "request-1");
        var task = new TenantContextTaskDecorator().decorate(() -> {
            assertEquals(caller, TenantContextHolder.getContext());
            assertEquals("request-1", MDC.get("requestId"));
            MDC.clear();
            TenantContextHolder.clear();
            throw new IllegalStateException();
        });
        assertThrows(IllegalStateException.class, task::run);
        assertEquals(caller, TenantContextHolder.getContext());
        assertEquals("request-1", MDC.get("requestId"));
        try (var executor = Executors.newSingleThreadExecutor()) {
            executor.submit(() -> assertThrows(IllegalStateException.class, task::run)).get();
            executor.submit(() -> {
                assertNull(TenantContextHolder.getContext());
                assertNull(MDC.get("requestId"));
            }).get();
        }
    }
}
