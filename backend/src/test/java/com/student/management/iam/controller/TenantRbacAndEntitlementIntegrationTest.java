package com.student.management.iam.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.student.management.iam.catalog.PermissionCatalog;
import com.student.management.iam.entity.*;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.repository.*;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("h2")
class TenantRbacAndEntitlementIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @Autowired
    private TenantContextFilter tenantContextFilter;

    private final ObjectMapper objectMapper = new ObjectMapper();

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

    private Organization schoolA;
    private Organization schoolB;
    private String principalAToken;
    private String principalBToken;
    private String accountantAToken;
    private String teacherBToken;
    private Long facultyRoleId;
    private Long attendanceMarkPermId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(tenantContextFilter, springSecurityFilterChain)
                .build();

        String suffix = String.valueOf(System.nanoTime());

        SubscriptionPlan plan = subscriptionPlanRepository.findByName("STANDARD")
                .orElseGet(() -> subscriptionPlanRepository.save(
                        new SubscriptionPlan("STANDARD", 1000, 50, 4900, "[\"STUDENT_CRUD\"]")));

        schoolA = organizationRepository.save(Organization.builder()
                .name("Alpha Academy " + suffix)
                .slug("alpha-" + suffix)
                .planId(plan.getId())
                .contactEmail("alpha-" + suffix + "@school.edu")
                .status(OrganizationStatus.ACTIVE)
                .enabledApplications(new HashSet<>(Arrays.asList("STUDENT_MANAGEMENT", "FEES_FINANCE", "IAM_GOVERNANCE")))
                .build());

        schoolB = organizationRepository.save(Organization.builder()
                .name("Beta High " + suffix)
                .slug("beta-" + suffix)
                .planId(plan.getId())
                .contactEmail("beta-" + suffix + "@school.edu")
                .status(OrganizationStatus.ACTIVE)
                .enabledApplications(new HashSet<>(Arrays.asList("ATTENDANCE", "ACADEMIC_MANAGEMENT", "IAM_GOVERNANCE")))
                .build());

        Permission rbacManage = permissionRepository.findByCode("rbac:manage").orElseThrow();
        Permission financeRead = permissionRepository.findByCode("finance:read").orElseThrow();
        Permission financeCollect = permissionRepository.findByCode("finance:collect").orElseThrow();
        Permission attendanceMark = permissionRepository.findByCode("attendance:mark").orElseThrow();
        Permission academicRead = permissionRepository.findByCode("academic:read").orElseThrow();
        attendanceMarkPermId = attendanceMark.getId();

        // Principals (rbac:manage)
        Role principalARole = createRoleWithPerms(schoolA.getId(), "PRINCIPAL_A_" + suffix, List.of(rbacManage));
        Role principalBRole = createRoleWithPerms(schoolB.getId(), "PRINCIPAL_B_" + suffix, List.of(rbacManage));

        User principalA = createUser("principal_a_" + suffix, "PRINCIPAL");
        User principalB = createUser("principal_b_" + suffix, "PRINCIPAL");
        createActiveMembershipWithRole(principalA.getId(), schoolA.getId(), principalARole.getId());
        createActiveMembershipWithRole(principalB.getId(), schoolB.getId(), principalBRole.getId());

        // School A Accountant (custom role name CUSTOM_BURSAR, finance only)
        Role bursarRole = createRoleWithPerms(schoolA.getId(), "CUSTOM_BURSAR_" + suffix, List.of(financeRead, financeCollect));
        User accountantA = createUser("accountant_a_" + suffix, "STAFF");
        createActiveMembershipWithRole(accountantA.getId(), schoolA.getId(), bursarRole.getId());

        // School B Teacher (custom role name CLASS_FACULTY, attendance mark + academic read-only)
        Role facultyRole = createRoleWithPerms(schoolB.getId(), "CLASS_FACULTY_" + suffix, List.of(attendanceMark, academicRead));
        facultyRoleId = facultyRole.getId();
        User teacherB = createUser("teacher_b_" + suffix, "STAFF");
        createActiveMembershipWithRole(teacherB.getId(), schoolB.getId(), facultyRole.getId());

        principalAToken = jwtTokenProvider.generateAccessToken(
                principalA.getId(), principalA.getUsername(), principalA.getEmail(), principalA.getRole(), false,
                Map.of("org_id", schoolA.getId(), "org_slug", schoolA.getSlug()));
        principalBToken = jwtTokenProvider.generateAccessToken(
                principalB.getId(), principalB.getUsername(), principalB.getEmail(), principalB.getRole(), false,
                Map.of("org_id", schoolB.getId(), "org_slug", schoolB.getSlug()));
        accountantAToken = jwtTokenProvider.generateAccessToken(
                accountantA.getId(), accountantA.getUsername(), accountantA.getEmail(), accountantA.getRole(), false,
                Map.of("org_id", schoolA.getId(), "org_slug", schoolA.getSlug()));
        teacherBToken = jwtTokenProvider.generateAccessToken(
                teacherB.getId(), teacherB.getUsername(), teacherB.getEmail(), teacherB.getRole(), false,
                Map.of("org_id", schoolB.getId(), "org_slug", schoolB.getSlug()));
    }

    private Role createRoleWithPerms(Long orgId, String name, List<Permission> perms) {
        Role role = roleRepository.save(Role.builder()
                .organizationId(orgId)
                .name(name)
                .description("Integration test role")
                .build());
        for (Permission p : perms) {
            rolePermissionRepository.save(RolePermission.builder()
                    .roleId(role.getId())
                    .permissionId(p.getId())
                    .build());
        }
        return role;
    }

    private User createUser(String username, String role) {
        return userRepository.save(User.builder()
                .username(username)
                .email(username + "@school.edu")
                .password(passwordEncoder.encode("Secret@123"))
                .fullName(username)
                .role(role)
                .isSuperAdmin(false)
                .build());
    }

    private void createActiveMembershipWithRole(Long userId, Long orgId, Long roleId) {
        Membership m = membershipRepository.save(Membership.builder()
                .userId(userId)
                .organizationId(orgId)
                .status(MembershipStatus.ACTIVE)
                .build());
        memberRoleMappingRepository.save(MemberRoleMapping.builder()
                .membershipId(m.getId())
                .roleId(roleId)
                .build());
    }

    @Test
    @DisplayName("IT-05: CatalogAndTemplateRoleSync seeds all PermissionCatalog entries")
    void testPermissionCatalogSeededIdempotently() {
        for (PermissionCatalog.PermissionDefinition def : PermissionCatalog.allDefinitions()) {
            assertTrue(permissionRepository.existsByCode(def.code()),
                    "Missing seeded permission code: " + def.code());
        }
    }

    @Test
    void studentTemplateDefaultsAreVisibleThroughTheRolePicker() throws Exception {
        var result = mockMvc.perform(get("/api/v1/iam/roles")
                        .header("Authorization", "Bearer " + principalAToken)
                        .header("X-Tenant-ID", schoolA.getId().toString()))
                .andExpect(status().isOk()).andReturn();
        Map<String, Set<String>> templates = new HashMap<>();
        for (var role : objectMapper.readTree(result.getResponse().getContentAsString())) {
            if (role.hasNonNull("organizationId")) continue;
            Set<String> codes = new HashSet<>();
            for (var permission : role.path("permissions")) {
                String code = permission.path("code").asText();
                if (code.startsWith("student:")) assertTrue(codes.add(code));
            }
            assertNull(templates.put(role.path("name").asText(), codes));
        }
        assertEquals(Set.of("student:read", "student:create", "student:update", "student:export"), templates.get("REGISTRAR"));
        assertEquals(Set.of("student:read", "student:health:read", "student:health:update", "student:health:counselling"),
                templates.get("MEDICAL_STAFF"));
        assertEquals(Set.of(), templates.get("TEACHER"));
        assertTrue(templates.get("SCHOOL_ADMIN").containsAll(templates.get("MEDICAL_STAFF")));
    }

    @Test
    @DisplayName("IT-06: GET /api/v1/iam/permissions filters catalog strictly by school enabled feature flags")
    void testPermissionPickerFilteredBySchoolFeatureFlags() throws Exception {
        MvcResult resA = mockMvc.perform(get("/api/v1/iam/permissions")
                        .header("Authorization", "Bearer " + principalAToken)
                        .header("X-Tenant-ID", String.valueOf(schoolA.getId())))
                .andExpect(status().isOk())
                .andReturn();

        Set<String> codesA = extractPermissionCodes(resA);
        assertTrue(codesA.contains("finance:collect"));
        assertTrue(codesA.contains("student:read"));
        assertTrue(codesA.contains("student:health:counselling"));
        assertTrue(codesA.contains("rbac:manage"));
        assertFalse(codesA.contains("academic:read"), "School A has ACADEMIC_MANAGEMENT disabled");

        MvcResult resB = mockMvc.perform(get("/api/v1/iam/permissions")
                        .header("Authorization", "Bearer " + principalBToken)
                        .header("X-Tenant-ID", String.valueOf(schoolB.getId())))
                .andExpect(status().isOk())
                .andReturn();

        Set<String> codesB = extractPermissionCodes(resB);
        assertTrue(codesB.contains("attendance:mark"));
        assertTrue(codesB.contains("academic:read"));
        assertFalse(codesB.contains("student:health:counselling"));
        assertTrue(codesB.contains("rbac:manage"));
        assertFalse(codesB.contains("finance:collect"), "School B has FEES_FINANCE disabled");
    }

    @Test
    @DisplayName("IT-07: School A Accountant (CUSTOM_BURSAR) sees ONLY FEES_FINANCE authorized")
    void testAccountantEntitlementIsolation() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/v1/applications/user-entitlements")
                        .param("orgSlug", schoolA.getSlug())
                        .header("Authorization", "Bearer " + accountantAToken)
                        .header("X-Tenant-ID", String.valueOf(schoolA.getId())))
                .andExpect(status().isOk())
                .andReturn();

        Map<String, Boolean> authMap = extractAuthorizedMap(res);
        assertTrue(authMap.get("FEES_FINANCE"));
        assertFalse(authMap.get("STUDENT_MANAGEMENT"));
        assertFalse(authMap.get("ATTENDANCE"));
        assertFalse(authMap.get("IAM_GOVERNANCE"));
    }

    @Test
    @DisplayName("IT-08: School B Teacher sees ATTENDANCE + Read-Only ACADEMIC_MANAGEMENT without write perms")
    void testTeacherEntitlementMixedWriteAndReadOnly() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/v1/applications/user-entitlements")
                        .param("orgSlug", schoolB.getSlug())
                        .header("Authorization", "Bearer " + teacherBToken)
                        .header("X-Tenant-ID", String.valueOf(schoolB.getId())))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        Map<String, Boolean> authMap = extractAuthorizedMap(res);

        assertTrue(authMap.get("ATTENDANCE"));
        assertTrue(authMap.get("ACADEMIC_MANAGEMENT"));
        assertFalse(authMap.get("FEES_FINANCE"));
        assertFalse(authMap.get("STUDENT_MANAGEMENT"));

        Set<String> effectivePerms = new HashSet<>();
        root.get("effectivePermissions").forEach(n -> effectivePerms.add(n.asText()));
        assertTrue(effectivePerms.contains("attendance:mark"));
        assertTrue(effectivePerms.contains("academic:read"));
        assertFalse(effectivePerms.contains("academic:update"));
        assertFalse(effectivePerms.contains("academic:create"));
    }

    @Test
    @DisplayName("IT-09: Cross-tenant spoofing (School A Accountant requesting School B slug) is denied")
    void testCrossTenantSlugSpoofingDenied() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/v1/applications/user-entitlements")
                        .param("orgSlug", schoolB.getSlug())
                        .header("Authorization", "Bearer " + accountantAToken))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertEquals(0, root.get("applications").size(), "Foreign tenant access must return 0 applications");
    }

    @Test
    @DisplayName("IT-10: Mid-session role permission update immediately evicts cache and revokes app access")
    void testMidSessionPermissionRevocationEvictsCache() throws Exception {
        // Warm cache for Teacher B
        mockMvc.perform(get("/api/v1/applications/user-entitlements")
                        .param("orgSlug", schoolB.getSlug())
                        .header("Authorization", "Bearer " + teacherBToken)
                        .header("X-Tenant-ID", String.valueOf(schoolB.getId())))
                .andExpect(status().isOk());

        // Principal B removes academic:read from CLASS_FACULTY, keeping only attendance:mark
        String updateBody = objectMapper.writeValueAsString(Map.of(
                "name", "CLASS_FACULTY_UPDATED_" + System.nanoTime(),
                "description", "Updated without academic:read",
                "permissionIds", List.of(attendanceMarkPermId)
        ));

        mockMvc.perform(put("/api/v1/iam/roles/" + facultyRoleId)
                        .header("Authorization", "Bearer " + principalBToken)
                        .header("X-Tenant-ID", String.valueOf(schoolB.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk());

        // Teacher B's next request must immediately show ACADEMIC_MANAGEMENT unauthorized
        MvcResult afterRevoke = mockMvc.perform(get("/api/v1/applications/user-entitlements")
                        .param("orgSlug", schoolB.getSlug())
                        .header("Authorization", "Bearer " + teacherBToken)
                        .header("X-Tenant-ID", String.valueOf(schoolB.getId())))
                .andExpect(status().isOk())
                .andReturn();

        Map<String, Boolean> authMap = extractAuthorizedMap(afterRevoke);
        assertTrue(authMap.get("ATTENDANCE"));
        assertFalse(authMap.get("ACADEMIC_MANAGEMENT"), "Revoked academic:read must immediately deny ACADEMIC_MANAGEMENT");
    }

    @Test
    @DisplayName("IT-11: Concurrent multi-tenant requests from School A and School B execute without leakage")
    void testConcurrentMultiTenantEntitlementRequests() throws Exception {
        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final boolean isSchoolA = (i % 2 == 0);
            futures.add(executor.submit(() -> {
                startLatch.await();
                String token = isSchoolA ? accountantAToken : teacherBToken;
                Organization org = isSchoolA ? schoolA : schoolB;
                MvcResult res = mockMvc.perform(get("/api/v1/applications/user-entitlements")
                                .param("orgSlug", org.getSlug())
                                .header("Authorization", "Bearer " + token)
                                .header("X-Tenant-ID", String.valueOf(org.getId())))
                        .andExpect(status().isOk())
                        .andReturn();

                Map<String, Boolean> authMap = extractAuthorizedMap(res);
                if (isSchoolA) {
                    return Boolean.TRUE.equals(authMap.get("FEES_FINANCE"))
                            && !Boolean.TRUE.equals(authMap.get("ATTENDANCE"));
                } else {
                    return Boolean.TRUE.equals(authMap.get("ATTENDANCE"))
                            && !Boolean.TRUE.equals(authMap.get("FEES_FINANCE"));
                }
            }));
        }

        startLatch.countDown();
        for (Future<Boolean> f : futures) {
            assertTrue(f.get(15, TimeUnit.SECONDS), "Concurrent tenant entitlement mismatch detected");
        }
        executor.shutdown();
    }

    @Test
    @DisplayName("IT-12 (Gap 2 Fix): Virtual threads handle concurrent cold-cache bursts without carrier pinning")
    void testVirtualThreadColdCacheConcurrency() throws Exception {
        int tasks = 40;
        try (ExecutorService vExecutor = Executors.newVirtualThreadPerTaskExecutor()) {
            CountDownLatch latch = new CountDownLatch(1);
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < tasks; i++) {
                final boolean isA = (i % 2 == 0);
                futures.add(vExecutor.submit(() -> {
                    latch.await();
                    String token = isA ? accountantAToken : teacherBToken;
                    Organization org = isA ? schoolA : schoolB;
                    MvcResult res = mockMvc.perform(get("/api/v1/applications/user-entitlements")
                                    .param("orgSlug", org.getSlug())
                                    .header("Authorization", "Bearer " + token)
                                    .header("X-Tenant-ID", String.valueOf(org.getId())))
                            .andExpect(status().isOk())
                            .andReturn();
                    Map<String, Boolean> map = extractAuthorizedMap(res);
                    return isA ? Boolean.TRUE.equals(map.get("FEES_FINANCE")) : Boolean.TRUE.equals(map.get("ATTENDANCE"));
                }));
            }
            latch.countDown();
            for (Future<Boolean> f : futures) {
                assertTrue(f.get(15, TimeUnit.SECONDS));
            }
        }
    }

    private Set<String> extractPermissionCodes(MvcResult result) throws Exception {
        JsonNode arr = objectMapper.readTree(result.getResponse().getContentAsString());
        Set<String> codes = new HashSet<>();
        arr.forEach(n -> codes.add(n.get("code").asText()));
        return codes;
    }

    private Map<String, Boolean> extractAuthorizedMap(MvcResult result) throws Exception {
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        Map<String, Boolean> map = new HashMap<>();
        root.get("applications").forEach(app ->
                map.put(app.get("code").asText(), app.get("isAuthorized").asBoolean()));
        return map;
    }
}
