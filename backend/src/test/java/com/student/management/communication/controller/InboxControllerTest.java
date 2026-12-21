package com.student.management.communication.controller;

import com.student.management.communication.api.NotificationCategory;
import com.student.management.communication.entity.UserNotification;
import com.student.management.communication.enums.NotificationSourceType;
import com.student.management.iam.entity.Membership;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.security.jwt.JwtTokenProvider;
import com.student.management.iam.user.entity.User;
import com.student.management.platform.entity.Organization;
import com.student.management.platform.entity.SubscriptionPlan;
import com.student.management.platform.enums.OrganizationStatus;
import com.student.management.shared.context.TenantContextHolder;
import com.student.management.shared.filter.RequestIdFilter;
import com.student.management.shared.filter.TenantContextFilter;
import jakarta.persistence.EntityManager;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static com.student.management.communication.api.NotificationCategory.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("h2")
@Transactional
class InboxControllerTest {
    private EntityManager em;
    private MockMvc mvc;
    private Long org;
    private Long user;
    private String auth;
    private String path;
    private Membership membership;

    @BeforeEach
    void setUp(@Autowired EntityManager entityManager, @Autowired WebApplicationContext context,
               @Autowired TenantContextFilter tenantFilter, @Autowired RequestIdFilter requestIdFilter,
               @Autowired @Qualifier("springSecurityFilterChain") Filter security, @Autowired JwtTokenProvider jwt) {
        em = entityManager;
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(requestIdFilter, security, tenantFilter).build();
        String slug = "inbox-" + System.nanoTime();
        var plan = SubscriptionPlan.builder().name(slug).build();
        em.persist(plan);
        var school = Organization.builder().slug(slug).name(slug).planId(plan.getId())
                .contactEmail(slug + "@school.example").build();
        em.persist(school);
        assertFalse(school.getEnabledApplicationCodes().contains("COMMUNICATION"));
        var staff = User.builder().username(slug).email(slug + "@example.org").role("STAFF")
                .password("unused-test-password").build();
        em.persist(staff);
        org = school.getId();
        user = staff.getId();
        membership = new Membership(user, org, MembershipStatus.ACTIVE);
        em.persist(membership);
        auth = "Bearer " + jwt.generateAccessToken(user, slug, staff.getEmail(), staff.getRole(), false,
                Map.of("org_id", org, "org_slug", slug));
        path = "/api/v1/" + slug + "/notifications";
    }

    private Long add(Long tenant, Long recipient, NotificationCategory category, boolean read) {
        var row = UserNotification.builder().organizationId(tenant).recipientUserId(recipient)
                .sourceType(NotificationSourceType.SYSTEM_EVENT).sourceId(512L).eventCode("IAM_ROLE_ASSIGNED")
                .title("New role").message("Role assigned").actionUrl("/dashboard").category(category).read(read).build();
        em.persist(row);
        return row.getId();
    }

    @Test
    void activeStaffWithoutCommunicationHaveAPersonalBellAndFilteredPages() throws Exception {
        Long oldest = add(org, user, IAM, false);
        Long newest = add(org, user, IAM, false);
        Long otherCategory = add(org, user, GENERAL, false);
        Long alreadyRead = add(org, user, IAM, true);
        add(org + 1, user, IAM, false);
        add(org, user + 1, IAM, false);
        mvc.perform(get(path + "/unread-count").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unreadCount").value(3))
                .andExpect(jsonPath("$.latestNotificationId").value(otherCategory));
        mvc.perform(get(path).header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20)).andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].id").value(alreadyRead))
                .andExpect(jsonPath("$.content[0].isRead").value(true))
                .andExpect(jsonPath("$.content[0].read").doesNotExist())
                .andExpect(jsonPath("$.content[0].organizationId").doesNotExist())
                .andExpect(jsonPath("$.content[0].recipientUserId").doesNotExist());
        mvc.perform(get(path).header("Authorization", auth).param("unreadOnly", "true")
                        .param("category", "IAM").param("size", "1").param("page", "1").param("sort", "id,asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2)).andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.content[0].id").value(newest))
                .andExpect(jsonPath("$.content[0].isRead").value(false))
                .andExpect(jsonPath("$.content[0].category").value("IAM"))
                .andExpect(jsonPath("$.content[0].sourceType").value("SYSTEM_EVENT"))
                .andExpect(jsonPath("$.content[0].sourceId").value(512))
                .andExpect(jsonPath("$.content[0].eventCode").value("IAM_ROLE_ASSIGNED"))
                .andExpect(jsonPath("$.content[0].priority").value("NORMAL"))
                .andExpect(jsonPath("$.content[0].title").value("New role"))
                .andExpect(jsonPath("$.content[0].message").value("Role assigned"))
                .andExpect(jsonPath("$.content[0].actionUrl").value("/dashboard"))
                .andExpect(jsonPath("$.content[0].createdAt").isNotEmpty());
        mvc.perform(get(path + "/").header("Authorization", auth).param("sort", "createdAt,asc").param("size", "100"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(oldest));
    }

    @Test
    void singleAndBulkReadsAreIdempotent() throws Exception {
        Long id = add(org, user, IAM, false);
        add(org, user, STAFF, false);
        String url = path + "/" + id + "/read";
        String first = mvc.perform(patch(url).header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.isRead").value(true)).andExpect(jsonPath("$.readAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(patch(url).header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(content().json(first));
        for (int expected : List.of(1, 0)) {
            mvc.perform(patch(path + "/read-all").header("Authorization", auth))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.markedCount").value(expected));
        }
        mvc.perform(get(path + "/unread-count").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unreadCount").value(0))
                .andExpect(jsonPath("$.latestNotificationId").hasJsonPath())
                .andExpect(jsonPath("$.latestNotificationId").isEmpty());
        mvc.perform(get(path).header("Authorization", auth).param("unreadOnly", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void unknownIdsForeignIdsAndMismatchedSlugAreNotFound() throws Exception {
        for (Long id : List.of(add(org + 1, user, IAM, false), add(org, user + 1, IAM, false), Long.MAX_VALUE)) {
            mvc.perform(patch(path + "/" + id + "/read").header("Authorization", auth))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Notification not found."));
        }
        mvc.perform(get("/api/v1/other/notifications").header("Authorization", auth)).andExpect(status().isNotFound());
        mvc.perform(patch("/api/v1/other/notifications/read-all").header("Authorization", auth))
                .andExpect(status().isNotFound());
    }

    @Test
    void authenticationAndLiveMembershipAreRequiredForReadsAndWrites() throws Exception {
        mvc.perform(get(path)).andExpect(status().isUnauthorized()).andExpect(header().exists("X-Request-ID"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty()).andExpect(jsonPath("$.status").value(401));
        for (var state : List.of(MembershipStatus.PENDING_APPROVAL, MembershipStatus.SUSPENDED, MembershipStatus.REJECTED)) {
            membership.setStatus(state);
            em.flush();
            mvc.perform(get(path + "/unread-count").header("Authorization", auth)).andExpect(status().isForbidden());
            var result = mvc.perform(patch(path + "/read-all").header("Authorization", auth))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.timestamp").isNotEmpty());
            if (state == MembershipStatus.SUSPENDED) {
                result.andExpect(jsonPath("$.message").value("Your institutional staff membership in '"
                        + em.find(Organization.class, org).getName() + "' is suspended by school administration. "
                        + "Write and edit operations are disabled in read-only mode."));
            }
            assertNull(TenantContextHolder.getContext());
            assertNull(MDC.get("requestId"));
        }
    }

    @Test
    void revokedMembershipStopsRequestsAndClearsRequestContext() throws Exception {
        em.remove(membership);
        em.flush();
        mvc.perform(get(path).header("Authorization", auth))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Membership Revoked"))
                .andExpect(header().exists("X-Request-ID")).andExpect(jsonPath("$.timestamp").isNotEmpty());
        assertNull(TenantContextHolder.getContext());
        assertNull(MDC.get("requestId"));
        assertNull(MDC.get("organizationId"));
        assertNull(MDC.get("userId"));
    }

    @Test
    void cachedReadsNeverDelaySuspensionOrReactivationForWrites() throws Exception {
        Long id = add(org, user, IAM, false);
        String firstId = mvc.perform(get(path).header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(header().exists("X-Request-ID"))
                .andReturn().getResponse().getHeader("X-Request-ID");
        em.clear();
        var school = em.find(Organization.class, org);
        String name = "School \"A\" \\ East\nCampus";
        school.setName(name);
        school.setStatus(OrganizationStatus.SUSPENDED);
        em.flush();
        mvc.perform(get(path + "/unread-count").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unreadCount").value(1));
        for (String action : List.of("/" + id + "/read", "/read-all")) {
            var response = mvc.perform(patch(path + action).header("Authorization", auth))
                    .andExpect(status().isForbidden()).andExpect(header().exists("X-Request-ID"))
                    .andExpect(jsonPath("$.status").value(403)).andExpect(jsonPath("$.timestamp").isNotEmpty())
                    .andExpect(jsonPath("$.error").value("Tenant Suspended"))
                    .andExpect(jsonPath("$.message").value("Organization '" + name + "' is suspended by platform administration. "
                            + "Write and edit operations are disabled in read-only mode."))
                    .andReturn().getResponse();
            assertNotEquals(firstId, response.getHeader("X-Request-ID"));
            assertNull(TenantContextHolder.getContext());
            assertNull(MDC.get("requestId"));
        }
        school.setStatus(OrganizationStatus.ACTIVE);
        em.flush();
        mvc.perform(patch(path + "/read-all").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.markedCount").value(1));
    }

    @Test
    void invalidFiltersPageSizeAndIdsReturnBadRequestEnvelopes() throws Exception {
        for (String param : List.of("size=101", "size=0", "page=-1", "page=oops", "category=UNKNOWN",
                "unreadOnly=invalid", "sort=recipientUserId", "sort=id,unknown")) {
            mvc.perform(get(path + "?" + param).header("Authorization", auth))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }
        for (String id : List.of("0", "abc")) {
            mvc.perform(patch(path + "/" + id + "/read").header("Authorization", auth))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        }
    }
}
