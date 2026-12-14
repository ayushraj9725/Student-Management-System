package com.student.management.iam.controller;

import com.student.management.iam.entity.MemberRoleMapping;
import com.student.management.iam.entity.Membership;
import com.student.management.iam.entity.Permission;
import com.student.management.iam.entity.Role;
import com.student.management.iam.entity.RolePermission;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.repository.MemberRoleMappingRepository;
import com.student.management.iam.repository.MembershipRepository;
import com.student.management.iam.repository.PermissionRepository;
import com.student.management.iam.repository.RolePermissionRepository;
import com.student.management.iam.repository.RoleRepository;
import com.student.management.iam.security.jwt.JwtTokenProvider;
import com.student.management.iam.user.entity.User;
import com.student.management.iam.user.repository.UserRepository;
import com.student.management.platform.entity.Organization;
import com.student.management.platform.entity.SubscriptionPlan;
import com.student.management.platform.enums.OrganizationStatus;
import com.student.management.platform.repository.OrganizationRepository;
import com.student.management.platform.repository.SubscriptionPlanRepository;
import com.student.management.shared.filter.TenantContextFilter;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("h2")
class RbacControllerSecurityAndConcurrencyTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @Autowired
    private TenantContextFilter tenantContextFilter;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired
    private MembershipRepository membershipRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private MemberRoleMappingRepository memberRoleMappingRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private Organization orgA;
    private Organization orgB;
    private String adminAToken;
    private String staffAToken;
    private Membership memberB;
    private Long permId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(tenantContextFilter, springSecurityFilterChain)
                .build();

        SubscriptionPlan plan = subscriptionPlanRepository.findByName("STANDARD")
                .orElseGet(() -> subscriptionPlanRepository.save(
                        new SubscriptionPlan("STANDARD", 1000, 50, 4900, "[\"STUDENT_CRUD\"]")));

        orgA = organizationRepository.findBySlug("school-a-test")
                .orElseGet(() -> organizationRepository.save(
                        new Organization("School A", "school-a-test", plan.getId(), OrganizationStatus.ACTIVE, "a@test.edu")));

        orgB = organizationRepository.findBySlug("school-b-test")
                .orElseGet(() -> organizationRepository.save(
                        new Organization("School B", "school-b-test", plan.getId(), OrganizationStatus.ACTIVE, "b@test.edu")));

        User adminA = userRepository.findByUsername("admin_a_test")
                .orElseGet(() -> userRepository.save(
                        new User("admin_a_test", "admina@test.edu", passwordEncoder.encode("Pass@123"), "Admin A", "SCHOOL_ADMIN", false)));
        Membership adminAMembership = membershipRepository.findByUserIdAndOrganizationId(adminA.getId(), orgA.getId())
                .orElseGet(() -> membershipRepository.save(new Membership(adminA.getId(), orgA.getId(), MembershipStatus.ACTIVE)));

        Permission rbacManagePerm = permissionRepository.findByCode("rbac:manage")
                .orElseGet(() -> permissionRepository.save(new Permission("rbac:manage", "Manage RBAC")));
        Role schoolAdminRole = roleRepository.findByNameAndOrganizationIdIsNull("SCHOOL_ADMIN")
                .orElseGet(() -> roleRepository.save(new Role(null, "SCHOOL_ADMIN", "Full administrative control")));
        if (!rolePermissionRepository.existsByRoleIdAndPermissionId(schoolAdminRole.getId(), rbacManagePerm.getId())) {
            rolePermissionRepository.save(new RolePermission(schoolAdminRole.getId(), rbacManagePerm.getId()));
        }
        if (!memberRoleMappingRepository.existsByMembershipIdAndRoleId(adminAMembership.getId(), schoolAdminRole.getId())) {
            memberRoleMappingRepository.save(new MemberRoleMapping(adminAMembership.getId(), schoolAdminRole.getId()));
        }

        User staffA = userRepository.findByUsername("staff_a_test")
                .orElseGet(() -> userRepository.save(
                        new User("staff_a_test", "staffa@test.edu", passwordEncoder.encode("Pass@123"), "Staff A", "STAFF", false)));
        if (!membershipRepository.existsByUserIdAndOrganizationId(staffA.getId(), orgA.getId())) {
            membershipRepository.save(new Membership(staffA.getId(), orgA.getId(), MembershipStatus.ACTIVE));
        }

        User userB = userRepository.findByUsername("user_b_test")
                .orElseGet(() -> userRepository.save(
                        new User("user_b_test", "userb@test.edu", passwordEncoder.encode("Pass@123"), "User B", "STAFF", false)));
        memberB = membershipRepository.findByUserIdAndOrganizationId(userB.getId(), orgB.getId())
                .orElseGet(() -> membershipRepository.save(new Membership(userB.getId(), orgB.getId(), MembershipStatus.PENDING_APPROVAL)));

        Permission perm = permissionRepository.findAll().stream().findFirst()
                .orElseGet(() -> permissionRepository.save(new Permission("student:read", "Read students")));
        permId = perm.getId();

        adminAToken = jwtTokenProvider.generateAccessToken(
                adminA.getId(), adminA.getUsername(), adminA.getEmail(), adminA.getRole(), false,
                Map.of("org_id", orgA.getId(), "org_slug", orgA.getSlug()));
        staffAToken = jwtTokenProvider.generateAccessToken(
                staffA.getId(), staffA.getUsername(), staffA.getEmail(), staffA.getRole(), false,
                Map.of("org_id", orgA.getId(), "org_slug", orgA.getSlug()));
    }

    @Test
    @DisplayName("@PreAuthorize: Non-admin STAFF user without rbac:manage gets 403 Forbidden on IAM endpoints")
    void nonAdminStaffRejectedWith403() throws Exception {
        mockMvc.perform(get("/api/v1/iam/members")
                        .header("Authorization", "Bearer " + staffAToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("@perm.has('rbac:manage'): Delegated STAFF user with rbac:manage permission gets 200 OK scoped to their org")
    void delegatedStaffWithRbacManageAllowed() throws Exception {
        // Create a custom role with rbac:manage via adminAToken and assign it to staffA
        Permission rbacPerm = permissionRepository.findByCode("rbac:manage")
                .orElseGet(() -> permissionRepository.save(new Permission("rbac:manage", "Manage RBAC")));
        String roleName = "IAM_DELEGATE_" + System.nanoTime();
        String createRoleBody = String.format(
                "{\"name\":\"%s\",\"description\":\"Delegated IAM\",\"permissionIds\":[%d]}",
                roleName, rbacPerm.getId());

        mockMvc.perform(post("/api/v1/iam/roles")
                        .header("Authorization", "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRoleBody))
                .andExpect(status().isCreated());

        Long roleId = roleRepository.findByNameAndOrganizationId(roleName, orgA.getId()).orElseThrow().getId();
        User staffAUser = userRepository.findByUsername("staff_a_test").orElseThrow();
        Membership staffAMembership = membershipRepository.findByUserIdAndOrganizationId(staffAUser.getId(), orgA.getId()).orElseThrow();

        mockMvc.perform(post("/api/v1/iam/members/" + staffAMembership.getId() + "/roles")
                        .header("Authorization", "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"ids\":[%d]}", roleId)))
                .andExpect(status().isOk());

        // Now staffAToken should be authorized to list members of orgA (200 OK)
        mockMvc.perform(get("/api/v1/iam/members")
                        .header("Authorization", "Bearer " + staffAToken))
                .andExpect(status().isOk());

        // And still blocked from touching orgB's memberB (404 Not Found)
        mockMvc.perform(get("/api/v1/iam/members/" + memberB.getId() + "/permissions")
                        .header("Authorization", "Bearer " + staffAToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("IDOR Guard: School A admin cannot approve or inspect School B memberId")
    void crossTenantIdorBlockedWith404() throws Exception {
        mockMvc.perform(post("/api/v1/iam/members/" + memberB.getId() + "/approve")
                        .header("Authorization", "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/iam/members/" + memberB.getId() + "/permissions")
                        .header("Authorization", "Bearer " + adminAToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Gap 1 Fix: Suspended SCHOOL_ADMIN or cross-tenant SCHOOL_ADMIN is rejected with 403 Forbidden")
    void suspendedOrCrossTenantSchoolAdminRejectedWith403() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        User suspendedAdmin = userRepository.save(
                new User("suspended_admin_" + suffix, "susp_" + suffix + "@test.edu",
                        passwordEncoder.encode("Pass@123"), "Suspended Admin", "SCHOOL_ADMIN", false));
        Membership suspendedMem = membershipRepository.save(
                new Membership(suspendedAdmin.getId(), orgA.getId(), MembershipStatus.SUSPENDED));
        Role schoolAdminRole = roleRepository.findByNameAndOrganizationIdIsNull("SCHOOL_ADMIN").orElseThrow();
        memberRoleMappingRepository.save(new MemberRoleMapping(suspendedMem.getId(), schoolAdminRole.getId()));

        String suspendedToken = jwtTokenProvider.generateAccessToken(
                suspendedAdmin.getId(), suspendedAdmin.getUsername(), suspendedAdmin.getEmail(),
                "SCHOOL_ADMIN", false, Map.of("org_id", orgA.getId(), "org_slug", orgA.getSlug()));

        // Suspended SCHOOL_ADMIN must NOT bypass @perm.has('rbac:manage')
        mockMvc.perform(get("/api/v1/iam/members")
                        .header("Authorization", "Bearer " + suspendedToken))
                .andExpect(status().isForbidden());

        // Active SCHOOL_ADMIN of orgA attempting to access orgB with a token scoped to orgB (no membership in orgB) must get 403 Forbidden
        User adminAUser = userRepository.findByUsername("admin_a_test").orElseThrow();
        String crossTenantToken = jwtTokenProvider.generateAccessToken(
                adminAUser.getId(), adminAUser.getUsername(), adminAUser.getEmail(),
                "SCHOOL_ADMIN", false, Map.of("org_id", orgB.getId(), "org_slug", orgB.getSlug()));
        mockMvc.perform(get("/api/v1/iam/members")
                        .header("Authorization", "Bearer " + crossTenantToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Concurrency: Simultaneous createCustomRole requests return 201 for one and 409 Conflict (never 500) for others")
    void concurrentCreateCustomRoleHandledCleanly() throws Exception {
        String roleName = "CONCURRENT_EXAM_LEAD_" + System.nanoTime();
        String payload = String.format(
                "{\"name\":\"%s\",\"description\":\"Concurrency test role\",\"permissionIds\":[%d,%d]}",
                roleName, permId, permId);

        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                startGate.await();
                return mockMvc.perform(post("/api/v1/iam/roles")
                                .header("Authorization", "Bearer " + adminAToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        startGate.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : futures) {
            statuses.add(f.get(15, TimeUnit.SECONDS));
        }
        pool.shutdown();

        long createdCount = statuses.stream().filter(s -> s == 201).count();
        long conflictCount = statuses.stream().filter(s -> s == 409).count();
        long serverErrorCount = statuses.stream().filter(s -> s >= 500).count();

        assertEquals(1, createdCount, "Exactly 1 concurrent request should succeed with 201, got: " + statuses);
        assertEquals(threads - 1, conflictCount, "Remaining concurrent requests should return 409 Conflict, got: " + statuses);
        assertEquals(0, serverErrorCount, "Zero requests should return 500 Internal Server Error, got: " + statuses);
        assertTrue(roleRepository.findByNameAndOrganizationId(roleName, orgA.getId()).isPresent());
    }
}
