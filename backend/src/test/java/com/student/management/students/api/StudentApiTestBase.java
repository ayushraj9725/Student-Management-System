package com.student.management.students.api;

import com.jayway.jsonpath.JsonPath;
import com.student.management.communication.controller.CommunicationApiFixture;
import com.student.management.communication.outbox.SchoolFixture;
import com.student.management.iam.repository.PermissionRepository;
import com.student.management.iam.security.jwt.JwtTokenProvider;
import com.student.management.platform.api.OrganizationCreated;
import com.student.management.platform.enums.InstitutionType;
import com.student.management.shared.filter.RequestIdFilter;
import com.student.management.shared.filter.TenantContextFilter;
import jakarta.persistence.EntityManager;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Two schools with the student application, one without it, and users holding different permissions.
 * School A users: registrar (read, create, update), manager (manage), viewer (parents section only),
 * plain (no permission), deleter (read, delete). School B has one registrar.
 */
@SpringBootTest
@ActiveProfiles("h2")
@Sql("/db/migration/V14__student_lookup_defaults.sql")
abstract class StudentApiTestBase {
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected org.springframework.context.ApplicationEventPublisher events;
    protected MockMvc mvc;
    protected SchoolFixture fixture;
    protected CommunicationApiFixture access;
    protected SchoolFixture.School schoolA;
    protected SchoolFixture.School schoolB;
    protected SchoolFixture.School noStudentApp;
    protected String registrar;
    protected String manager;
    protected String viewer;
    protected String plain;
    protected String deleter;
    protected String registrarB;
    protected String registrarNoApp;
    protected String base;

    @BeforeEach
    void setUpSchools(@Autowired EntityManager em, @Autowired PlatformTransactionManager txManager,
                      @Autowired WebApplicationContext context, @Autowired TenantContextFilter tenantFilter,
                      @Autowired RequestIdFilter requestIdFilter, @Autowired JwtTokenProvider jwt,
                      @Autowired PermissionRepository permissions,
                      @Autowired @Qualifier("springSecurityFilterChain") Filter security) {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(requestIdFilter, security, tenantFilter).build();
        fixture = new SchoolFixture(em, jdbc, txManager);
        access = new CommunicationApiFixture(em, jdbc, txManager, jwt, permissions);
        schoolA = fixture.school(Set.of("STUDENT_MANAGEMENT"), 5, false, false);
        schoolB = fixture.school(Set.of("STUDENT_MANAGEMENT"), 1, false, false);
        noStudentApp = fixture.school(Set.of(), 1, false, false);
        events.publishEvent(new OrganizationCreated(schoolA.id(), InstitutionType.SCHOOL));
        events.publishEvent(new OrganizationCreated(schoolB.id(), InstitutionType.SCHOOL));
        var a = schoolA.activeWithEmail();
        access.grant(schoolA, a.get(0), "student:read", "student:create", "student:update");
        access.grant(schoolA, a.get(1), "student:manage");
        access.grant(schoolA, a.get(2), "student:parents:read");
        access.grant(schoolA, a.get(4), "student:read", "student:delete");
        access.grant(schoolB, schoolB.activeWithEmail().get(0), "student:read", "student:create", "student:update", "student:manage");
        access.grant(noStudentApp, noStudentApp.activeWithEmail().get(0), "student:read", "student:create");
        registrar = access.token(schoolA, a.get(0));
        manager = access.token(schoolA, a.get(1));
        viewer = access.token(schoolA, a.get(2));
        plain = access.token(schoolA, a.get(3));
        deleter = access.token(schoolA, a.get(4));
        registrarB = access.token(schoolB, schoolB.activeWithEmail().get(0));
        registrarNoApp = access.token(noStudentApp, noStudentApp.activeWithEmail().get(0));
        base = "/api/v1/" + schoolA.slug() + "/students";
    }

    @AfterEach
    void cleanUpSchools() {
        access.cleanup(schoolA, schoolB, noStudentApp);
        fixture.cleanup();
    }

    protected ResultActions postJson(String token, String url, String body) throws Exception {
        return mvc.perform(post(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions putJson(String token, String url, String body) throws Exception {
        return mvc.perform(put(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions getJson(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", token));
    }

    protected Long standardId(String token, String schoolSlug, String name) throws Exception {
        String json = getJson(token, "/api/v1/" + schoolSlug + "/students/settings/standards")
                .andReturn().getResponse().getContentAsString();
        java.util.List<Number> ids = JsonPath.read(json, "$[?(@.name=='" + name + "')].id");
        return ids.get(0).longValue();
    }

    protected static String studentBody(String first, String last, String dob, String mobile, Long standardId,
                                        String admission, String overrideReason) {
        return "{\"firstName\":\"" + first + "\",\"lastName\":" + (last == null ? "null" : "\"" + last + "\"")
                + ",\"dateOfBirth\":\"" + dob + "\",\"gender\":\"MALE\",\"standardId\":" + standardId
                + (admission == null ? "" : ",\"admissionNumber\":\"" + admission + "\"")
                + (overrideReason == null ? "" : ",\"duplicateOverrideReason\":\"" + overrideReason + "\"")
                + ",\"parent\":{\"relationship\":\"FATHER\",\"fullName\":\"Rajesh Sharma\",\"mobile\":\"" + mobile + "\"}}";
    }

    protected Long createStudent(String token, String slug, String body) throws Exception {
        String json = postJson(token, "/api/v1/" + slug + "/students", body).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    protected int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }
}