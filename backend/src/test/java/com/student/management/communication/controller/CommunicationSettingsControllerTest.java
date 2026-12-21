package com.student.management.communication.controller;

import com.student.management.communication.api.*;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("h2")
class CommunicationSettingsControllerTest {
    @Autowired private OutboxProcessorService processor;
    @Autowired private NotificationDispatchPort dispatch;
    @Autowired private PlatformTransactionManager manager;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private EmailNotificationService email;
    private SchoolFixture fixture;
    private CommunicationApiFixture access;
    private MockMvc mvc;
    private SchoolFixture.School school;
    private String admin;
    private String reader;
    private String path;

    @BeforeEach
    void setUp(@Autowired EntityManager em, @Autowired WebApplicationContext context,
               @Autowired TenantContextFilter tenantFilter, @Autowired RequestIdFilter requestIdFilter,
               @Autowired JwtTokenProvider jwt, @Autowired PermissionRepository permissions,
               @Autowired @Qualifier("springSecurityFilterChain") Filter security) {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(requestIdFilter, security, tenantFilter).build();
        fixture = new SchoolFixture(em, jdbc, manager);
        access = new CommunicationApiFixture(em, jdbc, manager, jwt, permissions);
        school = fixture.school(true, 3, false, false);
        access.grant(school, school.activeWithEmail().get(0), "communication:manage", "communication:read");
        access.grant(school, school.activeWithEmail().get(1), "communication:read", "communication:broadcast");
        admin = access.token(school, school.activeWithEmail().get(0));
        reader = access.token(school, school.activeWithEmail().get(1));
        path = "/api/v1/" + school.slug() + "/communication";
        when(email.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.SENT);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM comm_templates WHERE organization_id = ?", school.id());
        access.cleanup(school);
        fixture.cleanup();
    }

    private MockHttpServletRequestBuilder put(String url, String token, String body) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(path + url)
                .header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private void roleAssigned() {
        new TransactionTemplate(manager).executeWithoutResult(s -> dispatch.dispatch(NotificationRequest.builder()
                .organizationId(school.id()).eventCode("IAM_ROLE_ASSIGNED").audience(AudienceSpec.allTenantUsers())
                .category(NotificationCategory.IAM).title("Role").message("You now coordinate Science")
                .idempotencyKey("k" + System.nanoTime()).syncExternal(true).build()));
        processor.runDueJobsInline();
    }

    @Test
    void onlyManagersCanChangeSettingsAndDefaultsComeFromTheSchool() throws Exception {
        mvc.perform(get(path + "/settings").header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.senderDisplayName").value("School " + school.slug()))
                .andExpect(jsonPath("$.emailSyncEnabled").value(true));
        String body = "{\"senderDisplayName\":\"DPS Notices\",\"replyToEmail\":\"office@dps.edu\",\"emailSyncEnabled\":false}";
        mvc.perform(put("/settings", reader, body)).andExpect(status().isForbidden());
        mvc.perform(get(path + "/settings").header("Authorization", reader)).andExpect(status().isForbidden());
        mvc.perform(put("/settings", admin, body)).andExpect(status().isOk()).andExpect(jsonPath("$.emailSyncEnabled").value(false));
        mvc.perform(put("/settings", admin, body.replace("false", "true").replace("office@dps.edu", "bad")))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/settings", admin, "{\"senderDisplayName\":\"\",\"emailSyncEnabled\":true}")).andExpect(status().isBadRequest());
        mvc.perform(get(path + "/settings").header("Authorization", admin)).andExpect(jsonPath("$.senderDisplayName").value("DPS Notices"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM comm_tenant_settings WHERE organization_id = ?", Long.class, school.id()));
    }

    @Test
    void eventRuleDecidesWhetherAnEventSendsEmail() throws Exception {
        mvc.perform(get(path + "/event-rules").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(17))
                .andExpect(jsonPath("$[?(@.eventCode=='IAM_ROLE_ASSIGNED')].emailEnabled").value(true))
                .andExpect(jsonPath("$[?(@.eventCode=='STUDENT_STATUS_UPDATED')].emailEnabled").value(false));
        roleAssigned();
        verify(email, times(3)).sendEmail(anyString(), anyString(), anyString(), anyString());
        mvc.perform(put("/event-rules/IAM_ROLE_ASSIGNED", admin, "{\"inAppEnabled\":true,\"emailEnabled\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.emailEnabled").value(false));
        roleAssigned();
        verify(email, times(3)).sendEmail(anyString(), anyString(), anyString(), anyString());
        assertEquals(6, jdbc.queryForObject("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ?", Long.class, school.id()));
        mvc.perform(put("/event-rules/NOT_AN_EVENT", admin, "{\"inAppEnabled\":true,\"emailEnabled\":true}")).andExpect(status().isBadRequest());
        mvc.perform(put("/event-rules/IAM_ROLE_ASSIGNED", admin, "{\"inAppEnabled\":false,\"emailEnabled\":true}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("In-app notifications are always on and cannot be switched off."));
    }

    @Test
    void schoolWordingReplacesTheDefaultAndOtherSchoolsAreUntouched() throws Exception {
        mvc.perform(get(path + "/templates?channel=EMAIL").header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.templateKey=='IAM_ROLE_ASSIGNED')].isCustomized").value(false));
        String custom = "{\"subjectTemplate\":\"[{{schoolName}}] New duty\",\"bodyTemplate\":\"Dear {{recipientName}}: {{message}}\",\"isActive\":true}";
        mvc.perform(put("/templates/IAM_ROLE_ASSIGNED/EMAIL", reader, custom)).andExpect(status().isForbidden());
        mvc.perform(put("/templates/IAM_ROLE_ASSIGNED/EMAIL", admin, custom)).andExpect(status().isOk())
                .andExpect(jsonPath("$.isCustomized").value(true));
        mvc.perform(put("/templates/IAM_ROLE_ASSIGNED/EMAIL", admin, custom.replace("New duty", "Newer duty"))).andExpect(status().isOk());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM comm_templates WHERE organization_id = ?", Long.class, school.id()));
        mvc.perform(get(path + "/templates?channel=EMAIL").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.templateKey=='IAM_ROLE_ASSIGNED')].subjectTemplate").value("[{{schoolName}}] Newer duty"))
                .andExpect(jsonPath("$[?(@.templateKey=='IAM_ROLE_ASSIGNED')].isCustomized").value(true));
        roleAssigned();
        var subject = ArgumentCaptor.forClass(String.class);
        var plain = ArgumentCaptor.forClass(String.class);
        verify(email, times(3)).sendEmail(anyString(), subject.capture(), plain.capture(), anyString());
        assertEquals("[School " + school.slug() + "] Newer duty", subject.getValue());
        assertTrue(plain.getValue().startsWith("Dear Person ") && plain.getValue().endsWith("You now coordinate Science"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM comm_templates WHERE organization_id IS NULL AND template_key = 'IAM_ROLE_ASSIGNED' AND channel = 'EMAIL'", Long.class));
    }

    @Test
    void badTemplatesAreRejectedBeforeTheyCanBreakMessages() throws Exception {
        String ok = "\"bodyTemplate\":\"Hi {{recipientName}}\"";
        mvc.perform(put("/templates/IAM_ROLE_ASSIGNED/EMAIL", admin, "{\"subjectTemplate\":\"S\"," + ok.replace("Hi", "Hi {{password}} {{token}}") + "}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("password, token")));
        mvc.perform(put("/templates/IAM_ROLE_ASSIGNED/EMAIL", admin, "{" + ok + "}")).andExpect(status().isBadRequest());
        mvc.perform(put("/templates/IAM_ROLE_ASSIGNED/SMS", admin, "{\"subjectTemplate\":\"S\"," + ok + "}")).andExpect(status().isBadRequest());
        mvc.perform(put("/templates/MADE_UP/IN_APP", admin, "{" + ok + "}")).andExpect(status().isBadRequest());
        mvc.perform(put("/templates/IAM_ROLE_ASSIGNED/IN_APP", admin, "{\"bodyTemplate\":\" \"}")).andExpect(status().isBadRequest());
        mvc.perform(put("/templates/IAM_ROLE_ASSIGNED/IN_APP", admin, "{" + ok + "}")).andExpect(status().isOk());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM comm_templates WHERE organization_id = ?", Long.class, school.id()));
    }

    @Test
    void deliveryLogsShowWhatHappenedForThisSchoolOnly() throws Exception {
        var other = fixture.school(true, 2, false, false);
        try {
            roleAssigned();
            mvc.perform(get(path + "/delivery-logs").header("Authorization", reader)).andExpect(status().isForbidden());
            mvc.perform(get(path + "/delivery-logs?status=SENT&channel=EMAIL&sourceType=SYSTEM_EVENT").header("Authorization", admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3))
                    .andExpect(jsonPath("$.content[0].status").value("SENT")).andExpect(jsonPath("$.content[0].eventCode").value("IAM_ROLE_ASSIGNED"));
            mvc.perform(get(path + "/delivery-logs?status=FAILED").header("Authorization", admin)).andExpect(jsonPath("$.totalElements").value(0));
            mvc.perform(get(path + "/delivery-logs?size=101").header("Authorization", admin)).andExpect(status().isBadRequest());
            mvc.perform(get("/api/v1/" + other.slug() + "/communication/delivery-logs").header("Authorization", admin)).andExpect(status().is4xxClientError());
        } finally {
            fixture.cleanup();
        }
    }
}
