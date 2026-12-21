package com.student.management.communication;

import com.jayway.jsonpath.JsonPath;
import com.student.management.communication.controller.CommunicationApiFixture;
import com.student.management.communication.outbox.OutboxProcessorService;
import com.student.management.communication.outbox.SchoolFixture;
import com.student.management.iam.api.EmailSendOutcome;
import com.student.management.iam.repository.PermissionRepository;
import com.student.management.iam.security.jwt.JwtTokenProvider;
import com.student.management.iam.service.EmailNotificationService;
import com.student.management.shared.filter.RequestIdFilter;
import com.student.management.shared.filter.TenantContextFilter;
import jakarta.persistence.EntityManager;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Business flows and attacks across the whole module with the real filters, database and engine.
 */
@SpringBootTest
@ActiveProfiles("h2")
class CommunicationModuleIntegrationTest {
    @Autowired private OutboxProcessorService processor;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private EmailNotificationService email;
    private SchoolFixture fixture;
    private CommunicationApiFixture access;
    private MockMvc mvc;
    private SchoolFixture.School a;
    private SchoolFixture.School b;
    private String principalA;
    private String staffA;
    private String principalB;
    private String path;

    @BeforeEach
    void setUp(@Autowired EntityManager em, @Autowired PlatformTransactionManager manager,
               @Autowired WebApplicationContext context, @Autowired TenantContextFilter tenantFilter,
               @Autowired RequestIdFilter requestIdFilter, @Autowired JwtTokenProvider jwt,
               @Autowired PermissionRepository permissions,
               @Autowired @Qualifier("springSecurityFilterChain") Filter security) {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(requestIdFilter, security, tenantFilter).build();
        fixture = new SchoolFixture(em, jdbc, manager);
        access = new CommunicationApiFixture(em, jdbc, manager, jwt, permissions);
        a = fixture.school(true, 4, false, true);
        b = fixture.school(true, 3, false, false);
        access.grant(a, a.activeWithEmail().get(0), "communication:broadcast", "communication:read", "communication:manage");
        access.grant(b, b.activeWithEmail().get(0), "communication:broadcast", "communication:read", "communication:manage");
        principalA = access.token(a, a.activeWithEmail().get(0));
        staffA = access.token(a, a.activeWithEmail().get(1));
        principalB = access.token(b, b.activeWithEmail().get(0));
        path = "/api/v1/" + a.slug() + "/communication";
        when(email.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.SENT);
    }

    @AfterEach
    void cleanUp() {
        access.cleanup(a, b);
        fixture.cleanup();
    }

    private String announce(String extra) {
        return "{\"title\":\"Fee notice\",\"message\":\"Pay by Friday\",\"category\":\"GENERAL\","
                + "\"audienceType\":\"ALL_TENANT_USERS\"" + extra + "}";
    }

    private Long publish(String token, String slug, String body) throws Exception {
        String response = mvc.perform(post("/api/v1/" + slug + "/communication/announcements").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.parse(response).read("$.id", Long.class);
    }

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    @Test
    void principalBroadcastReachesEveryActiveStaffBellAndStaffCanReadAndClearIt() throws Exception {
        Long id = publish(principalA, a.slug(), announce(",\"syncEmail\":true"));
        processor.runDueJobsInline();
        mvc.perform(get("/api/v1/" + a.slug() + "/notifications/unread-count").header("Authorization", staffA))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unreadCount").value(1));
        mvc.perform(get("/api/v1/" + a.slug() + "/notifications").header("Authorization", staffA))
                .andExpect(jsonPath("$.content[0].sourceType").value("ANNOUNCEMENT"))
                .andExpect(jsonPath("$.content[0].sourceId").value(id)).andExpect(jsonPath("$.content[0].title").value("Fee notice"));
        mvc.perform(patch("/api/v1/" + a.slug() + "/notifications/read-all").header("Authorization", staffA))
                .andExpect(jsonPath("$.markedCount").value(1));
        mvc.perform(get("/api/v1/" + a.slug() + "/notifications/unread-count").header("Authorization", staffA))
                .andExpect(jsonPath("$.unreadCount").value(0));
        assertEquals(4, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", a.id()));
        verify(email, times(4)).sendEmail(anyString(), anyString(), anyString(), anyString());
        assertEquals(0, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", b.id()));
    }

    @Test
    void anotherSchoolCannotReadChangeOrTargetThisSchoolsData() throws Exception {
        Long id = publish(principalA, a.slug(), announce(""));
        processor.runDueJobsInline();
        String foreign = "/api/v1/" + b.slug() + "/communication";
        mvc.perform(get(foreign + "/announcements/" + id).header("Authorization", principalB)).andExpect(status().isNotFound());
        mvc.perform(get(path + "/announcements/" + id).header("Authorization", principalB)).andExpect(status().isNotFound());
        mvc.perform(post(path + "/announcements").header("Authorization", principalB).contentType(MediaType.APPLICATION_JSON)
                .content(announce(""))).andExpect(status().isNotFound());
        mvc.perform(get(foreign + "/announcements").header("Authorization", principalB).header("X-Tenant-ID", a.id().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(path + "/delivery-logs").header("Authorization", principalB).header("X-Tenant-Slug", a.slug()))
                .andExpect(status().isNotFound());
        mvc.perform(put(path + "/settings").header("Authorization", principalB).contentType(MediaType.APPLICATION_JSON)
                .content("{\"senderDisplayName\":\"Hacked\",\"emailSyncEnabled\":false}")).andExpect(status().isNotFound());
        assertEquals(0, count("SELECT COUNT(*) FROM comm_tenant_settings"));
    }

    @Test
    void naughtyAudienceIdsFromAnotherSchoolReachNobodyThere() throws Exception {
        Long foreignUser = b.activeWithEmail().get(1);
        Long foreignGroup = access.group(b, "Their group", foreignUser);
        publish(principalA, a.slug(), announce("").replace("ALL_TENANT_USERS\"", "INDIVIDUAL_USERS\",\"audienceTargetIds\":["
                + foreignUser + "," + a.activeWithEmail().get(1) + "]"));
        publish(principalA, a.slug(), announce("").replace("ALL_TENANT_USERS\"", "SCHOOL_GROUPS\",\"audienceTargetIds\":[" + foreignGroup + "]"));
        processor.runDueJobsInline();
        assertEquals(0, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ? OR recipient_user_id = ?", b.id(), foreignUser));
        assertEquals(1, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", a.id()));
    }

    @Test
    void settingsOfOneSchoolNeverChangeAnother() throws Exception {
        mvc.perform(put(path + "/settings").header("Authorization", principalA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"senderDisplayName\":\"A Notices\",\"emailSyncEnabled\":false}")).andExpect(status().isOk());
        publish(principalB, b.slug(), announce(",\"syncEmail\":true"));
        processor.runDueJobsInline();
        verify(email, times(3)).sendEmail(anyString(), anyString(), anyString(), anyString());
        mvc.perform(post(path + "/announcements").header("Authorization", principalA).contentType(MediaType.APPLICATION_JSON)
                .content(announce(",\"syncEmail\":true"))).andExpect(status().isBadRequest());
    }

    @Test
    void doubleSubmitFromTwoTabsCreatesExactlyOneAnnouncement() throws Exception {
        var barrier = new CyclicBarrier(2);
        var codes = new ArrayList<Integer>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var tasks = new ArrayList<java.util.concurrent.Future<Integer>>();
            for (int i = 0; i < 2; i++) {
                tasks.add(pool.submit(() -> {
                    barrier.await(10, TimeUnit.SECONDS);
                    return mvc.perform(post(path + "/announcements").header("Authorization", principalA)
                            .contentType(MediaType.APPLICATION_JSON).content(announce(",\"idempotencyKey\":\"tab\"")))
                            .andReturn().getResponse().getStatus();
                }));
            }
            for (var task : tasks) codes.add(task.get(30, TimeUnit.SECONDS));
        }
        assertTrue(codes.stream().allMatch(c -> c == 202 || c == 409), "got " + codes);
        assertTrue(codes.contains(202), "got " + codes);
        assertEquals(1, count("SELECT COUNT(*) FROM comm_announcements WHERE organization_id = ?", a.id()));
        processor.runDueJobsInline();
        assertEquals(4, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", a.id()));
    }

    @Test
    void mailProviderOutageKeepsBellDeliveryAndShowsFailuresHonestly() throws Exception {
        when(email.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.FAILED);
        Long id = publish(principalA, a.slug(), announce(",\"syncEmail\":true"));
        processor.runDueJobsInline();
        mvc.perform(get(path + "/announcements/" + id).header("Authorization", principalA))
                .andExpect(jsonPath("$.status").value("COMPLETED")).andExpect(jsonPath("$.deliverySummary.inAppDelivered").value(4))
                .andExpect(jsonPath("$.deliverySummary.emailFailed").value(4)).andExpect(jsonPath("$.deliverySummary.emailSent").value(0));
        mvc.perform(get(path + "/delivery-logs?status=FAILED").header("Authorization", principalA))
                .andExpect(jsonPath("$.totalElements").value(4)).andExpect(jsonPath("$.content[0].errorMessage").value("PROVIDER_ERROR"));
        when(email.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.SENT);
        jdbc.update("UPDATE comm_outbox_jobs SET next_retry_at = DATEADD('MINUTE', -1, CURRENT_TIMESTAMP) WHERE status = 'PENDING'");
        processor.runDueJobsInline();
        mvc.perform(get(path + "/announcements/" + id).header("Authorization", principalA))
                .andExpect(jsonPath("$.deliverySummary.emailSent").value(4)).andExpect(jsonPath("$.deliverySummary.emailFailed").value(0));
    }

    @Test
    void hostileTextIsNeverExecutableInEmail() throws Exception {
        publish(principalA, a.slug(), announce(",\"syncEmail\":true").replace("Pay by Friday", "<script>alert(1)</script> & <img src=x onerror=y>"));
        processor.runDueJobsInline();
        var html = ArgumentCaptor.forClass(String.class);
        verify(email, atLeastOnce()).sendEmail(anyString(), anyString(), anyString(), html.capture());
        assertTrue(html.getAllValues().stream().noneMatch(h -> h.contains("<script>") || h.contains("<img")));
        assertTrue(html.getValue().contains("&lt;script&gt;"));
    }

    @Test
    void abuseInputsAreRejectedBeforeAnyWorkIsQueued() throws Exception {
        String ids = String.join(",", java.util.Collections.nCopies(1001, "1"));
        for (String bad : new String[]{announce(",\"audienceTargetIds\":[" + ids + "]").replace("ALL_TENANT_USERS", "ROLES"),
                announce("").replace("Pay by Friday", "x".repeat(5001)), announce("").replace("Fee notice", "ab"),
                announce(",\"actionUrl\":\"javascript:alert(1)\""), announce("").replace("GENERAL", "NOPE")}) {
            mvc.perform(post(path + "/announcements").header("Authorization", principalA).contentType(MediaType.APPLICATION_JSON)
                    .content(bad)).andExpect(status().isBadRequest());
        }
        assertEquals(0, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE organization_id = ?", a.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_announcements WHERE organization_id = ?", a.id()));
    }

    @Test
    void suspendedSchoolAndSuspendedStaffAreReadOnlyOrBlocked() throws Exception {
        Long id = publish(principalA, a.slug(), announce(""));
        jdbc.update("UPDATE organizations SET status = 'SUSPENDED' WHERE id = ?", a.id());
        mvc.perform(post(path + "/announcements").header("Authorization", principalA).contentType(MediaType.APPLICATION_JSON)
                .content(announce(""))).andExpect(status().isForbidden());
        mvc.perform(put(path + "/settings").header("Authorization", principalA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"senderDisplayName\":\"x\",\"emailSyncEnabled\":true}")).andExpect(status().isForbidden());
        mvc.perform(get(path + "/announcements/" + id).header("Authorization", principalA)).andExpect(status().isOk());
        String suspended = access.token(a, a.suspended());
        mvc.perform(get("/api/v1/" + a.slug() + "/notifications/unread-count").header("Authorization", suspended))
                .andExpect(status().isForbidden());
        assertEquals(1, count("SELECT COUNT(*) FROM comm_announcements WHERE organization_id = ?", a.id()));
    }
}
