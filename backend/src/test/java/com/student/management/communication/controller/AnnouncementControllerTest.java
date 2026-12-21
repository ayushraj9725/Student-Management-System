package com.student.management.communication.controller;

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
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("h2")
class AnnouncementControllerTest {
    @Autowired private OutboxProcessorService processor;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private EmailNotificationService email;
    private SchoolFixture fixture;
    private CommunicationApiFixture access;
    private MockMvc mvc;
    private SchoolFixture.School school;
    private SchoolFixture.School noCommunication;
    private String broadcaster;
    private String reader;
    private String plain;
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
        school = fixture.school(true, 3, true, true);
        noCommunication = fixture.school(false, 1, false, false);
        var users = school.activeWithEmail();
        access.grant(school, users.get(0), "communication:broadcast", "communication:read");
        access.grant(school, users.get(1), "communication:read");
        access.grant(noCommunication, noCommunication.activeWithEmail().get(0), "communication:broadcast");
        broadcaster = access.token(school, users.get(0));
        reader = access.token(school, users.get(1));
        plain = access.token(school, users.get(2));
        path = "/api/v1/" + school.slug() + "/communication";
        when(email.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(EmailSendOutcome.SENT);
    }

    @AfterEach
    void cleanUp() {
        access.cleanup(school, noCommunication);
        fixture.cleanup();
    }

    private MockHttpServletRequestBuilder publish(String token, String body) {
        return post(path + "/announcements").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String body(String extra) {
        return "{\"title\":\"Staff meeting\",\"message\":\"Meeting at 3 PM\",\"category\":\"STAFF\","
                + "\"audienceType\":\"ALL_TENANT_USERS\"" + extra + "}";
    }

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    @Test
    void publishDeliversInAppToActiveMembersAndShowsProgress() throws Exception {
        var response = mvc.perform(publish(broadcaster, body(",\"idempotencyKey\":\"k1\"")))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("PROCESSING"))
                .andExpect(jsonPath("$.channels[0]").value("IN_APP")).andExpect(jsonPath("$.channels.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        Long id = com.jayway.jsonpath.JsonPath.parse(response).read("$.id", Long.class);
        processor.runDueJobsInline();
        mvc.perform(get(path + "/announcements/" + id).header("Authorization", reader))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.totalRecipients").value(4))
                .andExpect(jsonPath("$.deliverySummary.inAppDelivered").value(4))
                .andExpect(jsonPath("$.deliverySummary.emailSent").value(0))
                .andExpect(jsonPath("$.message").value("Meeting at 3 PM"));
        assertEquals(0, count("SELECT COUNT(*) FROM comm_user_notifications WHERE organization_id = ? AND recipient_user_id = ?",
                school.id(), school.suspended()), "suspended member gets nothing");
    }

    @Test
    void samePublishKeyNeverCreatesASecondAnnouncement() throws Exception {
        String first = mvc.perform(publish(broadcaster, body(",\"idempotencyKey\":\"same\""))).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String second = mvc.perform(publish(broadcaster, body(",\"idempotencyKey\":\"same\""))).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        assertEquals((Object) com.jayway.jsonpath.JsonPath.read(first, "$.id").toString(),
                com.jayway.jsonpath.JsonPath.read(second, "$.id").toString());
        assertEquals(1, count("SELECT COUNT(*) FROM comm_announcements WHERE organization_id = ?", school.id()));
        assertEquals(1, count("SELECT COUNT(*) FROM comm_outbox_jobs WHERE organization_id = ?", school.id()));
    }

    @Test
    void emailGoesOutOnlyWhenAskedAndAllowed() throws Exception {
        var response = mvc.perform(publish(broadcaster, body(",\"syncEmail\":true"))).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.channels.length()").value(2)).andReturn().getResponse().getContentAsString();
        Long id = com.jayway.jsonpath.JsonPath.parse(response).read("$.id", Long.class);
        processor.runDueJobsInline();
        mvc.perform(get(path + "/announcements/" + id).header("Authorization", broadcaster))
                .andExpect(jsonPath("$.deliverySummary.emailSent").value(3))
                .andExpect(jsonPath("$.deliverySummary.emailSkipped").value(1));
        jdbc.update("INSERT INTO comm_tenant_settings (organization_id, sender_display_name, email_sync_enabled,"
                + " whatsapp_sync_enabled, sms_sync_enabled, created_at) VALUES (?, 'DPS', FALSE, FALSE, FALSE, CURRENT_TIMESTAMP)", school.id());
        mvc.perform(publish(broadcaster, body(",\"syncEmail\":true"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Email sync is switched off")));
    }

    @Test
    void onlyPermittedMembersOfSchoolsWithCommunicationCanUseIt() throws Exception {
        mvc.perform(publish(reader, body(""))).andExpect(status().isForbidden());
        mvc.perform(get(path + "/announcements").header("Authorization", plain)).andExpect(status().isForbidden());
        mvc.perform(get(path + "/audience-options").header("Authorization", reader)).andExpect(status().isForbidden());
        mvc.perform(get(path + "/announcements")).andExpect(status().isUnauthorized());
        String other = access.token(noCommunication, noCommunication.activeWithEmail().get(0));
        mvc.perform(post("/api/v1/" + noCommunication.slug() + "/communication/announcements").header("Authorization", other)
                .contentType(MediaType.APPLICATION_JSON).content(body(""))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/" + noCommunication.slug() + "/notifications/unread-count").header("Authorization", other))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/" + noCommunication.slug() + "/communication/announcements").header("Authorization", broadcaster))
                .andExpect(status().is4xxClientError());
        assertEquals(0, count("SELECT COUNT(*) FROM comm_announcements"));
    }

    @Test
    void badInputIsRejectedWithClearMessages() throws Exception {
        for (String bad : new String[]{
                "{\"title\":\" \",\"message\":\"Meeting at 3 PM\",\"category\":\"STAFF\",\"audienceType\":\"ALL_TENANT_USERS\"}",
                body(",\"audienceTargetIds\":[1]"),
                "{\"title\":\"Staff meeting\",\"message\":\"Meeting at 3 PM\",\"category\":\"STAFF\",\"audienceType\":\"SCHOOL_GROUPS\"}",
                "{\"title\":\"Staff meeting\",\"message\":\"Meeting at 3 PM\",\"category\":\"STAFF\",\"audienceType\":\"ALL_STUDENTS\"}",
                body(",\"actionUrl\":\"https://evil.example\""), body(",\"actionUrl\":\"//evil.example\""),
                body(",\"idempotencyKey\":\"" + "x".repeat(101) + "\""), "{\"title\":\"Staff meeting\"}", "not json"}) {
            mvc.perform(publish(broadcaster, bad)).andExpect(status().isBadRequest());
        }
        mvc.perform(get(path + "/announcements?size=101").header("Authorization", reader)).andExpect(status().isBadRequest());
        mvc.perform(get(path + "/announcements?status=WRONG").header("Authorization", reader)).andExpect(status().isBadRequest());
        assertEquals(0, count("SELECT COUNT(*) FROM comm_announcements WHERE organization_id = ?", school.id()));
    }

    @Test
    void listFiltersAndSearchStayInsideTheSchool() throws Exception {
        mvc.perform(publish(broadcaster, body(""))).andExpect(status().isAccepted());
        mvc.perform(publish(broadcaster, body("").replace("Staff meeting", "Fee 100% due").replace("STAFF", "GENERAL")))
                .andExpect(status().isAccepted());
        mvc.perform(get(path + "/announcements").header("Authorization", reader))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Fee 100% due"));
        mvc.perform(get(path + "/announcements?category=STAFF").header("Authorization", reader))
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].title").value("Staff meeting"));
        mvc.perform(get(path + "/announcements").param("search", "100%").header("Authorization", reader))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get(path + "/announcements").param("search", "%").header("Authorization", reader))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get(path + "/announcements").param("search", "MEETING").header("Authorization", reader))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get(path + "/announcements?size=1&page=1").header("Authorization", reader))
                .andExpect(jsonPath("$.content.length()").value(1)).andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get(path + "/announcements/999999").header("Authorization", reader)).andExpect(status().isNotFound());
    }

    @Test
    void audienceOptionsListGroupsWithActiveCountsAndRoles() throws Exception {
        var users = school.activeWithEmail();
        Long group = access.group(school, "Science", users.get(0), users.get(1), school.suspended());
        mvc.perform(get(path + "/audience-options").header("Authorization", broadcaster))
                .andExpect(status().isOk()).andExpect(jsonPath("$.supportedTargetTypes.length()").value(4))
                .andExpect(jsonPath("$.schoolGroups[0].id").value(group))
                .andExpect(jsonPath("$.schoolGroups[0].memberCount").value(2))
                .andExpect(jsonPath("$.roles").isArray());
    }
}
