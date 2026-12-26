package com.student.management.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.student.management.iam.security.jwt.JwtTokenProvider;
import com.student.management.iam.user.entity.User;
import com.student.management.iam.user.repository.UserRepository;
import com.student.management.platform.dto.request.CreateOrganizationRequest;
import com.student.management.platform.entity.Organization;
import com.student.management.platform.entity.SubscriptionPlan;
import com.student.management.platform.enums.OrganizationStatus;
import com.student.management.platform.repository.OrganizationRepository;
import com.student.management.platform.repository.SubscriptionPlanRepository;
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

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("h2")
class PlatformOnboardingIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private com.student.management.students.repository.StudentStandardRepository standards;

    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private SubscriptionPlan plan;
    private String superAdminToken;
    private String nonPlatformToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(springSecurityFilterChain)
                .build();

        plan = subscriptionPlanRepository.findAll().stream().findFirst().orElseGet(() ->
                subscriptionPlanRepository.save(SubscriptionPlan.builder()
                        .name("ENTERPRISE_TEST")
                        .maxStudents(5000)
                        .maxStaff(500)
                        .priceCents(9900)
                        .build()));

        User superAdmin = userRepository.findByUsername("platform_it_admin").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("platform_it_admin")
                        .email("platform_it_admin@myschoolcare.local")
                        .fullName("Platform IT Admin")
                        .password(passwordEncoder.encode("Secret@123"))
                        .role("PLATFORM_SUPER_ADMIN")
                        .isSuperAdmin(true)
                        .build()));

        superAdminToken = jwtTokenProvider.generateAccessToken(
                superAdmin.getId(),
                superAdmin.getUsername(),
                "PLATFORM_SUPER_ADMIN",
                null,
                null,
                Collections.emptyMap()
        );

        User teacher = userRepository.findByUsername("school_it_teacher").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("school_it_teacher")
                        .email("school_it_teacher@myschoolcare.local")
                        .fullName("School Teacher")
                        .password(passwordEncoder.encode("Secret@123"))
                        .role("TEACHER")
                        .isSuperAdmin(false)
                        .build()));

        nonPlatformToken = jwtTokenProvider.generateAccessToken(
                teacher.getId(),
                teacher.getUsername(),
                "TEACHER",
                null,
                null,
                Collections.emptyMap()
        );
    }

    @Test
    @DisplayName("Full Onboarding Lifecycle: PENDING_ACTIVATION -> Resend Invite -> OTP + Reset Password -> ACTIVE")
    void fullOnboardingActivationAndResendInviteFlow() throws Exception {
        String uniqueSuffix = String.valueOf(System.currentTimeMillis());
        String slug = "oxford-it-" + uniqueSuffix;
        String email = "principal-" + uniqueSuffix + "@oxfordit.edu";

        Set<String> enabledApps = Set.of(
                "STUDENT_MANAGEMENT", "ADMISSIONS", "STAFF_MANAGEMENT", "ACADEMIC_MANAGEMENT",
                "ATTENDANCE", "FEES_FINANCE", "EXAMINATIONS", "LIBRARY", "COMMUNICATION"
        );
        CreateOrganizationRequest createReq = CreateOrganizationRequest.builder()
                .name("Oxford IT School " + uniqueSuffix)
                .slug(slug)
                .planId(plan.getId())
                .contactEmail(email)
                .enabledApplications(enabledApps)
                .build();

        // 1. Onboard organization -> starts as PENDING_ACTIVATION
        MvcResult createResult = mockMvc.perform(post("/api/v1/platform/organizations")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long orgId = createdJson.get("id").asLong();
        assertEquals(15, standards.countByOrganizationId(orgId));
        assertEquals("PENDING_ACTIVATION", createdJson.get("status").asText());
        assertNotNull(createdJson.get("activationOtp").asText());

        // 2. Unauthorized user cannot resend invite (403 Forbidden)
        mockMvc.perform(post("/api/v1/platform/organizations/" + orgId + "/resend-invite")
                        .header("Authorization", "Bearer " + nonPlatformToken))
                .andExpect(status().isForbidden());

        // 3. Platform Super Admin resends invite -> 200 OK with fresh OTP
        MvcResult resendResult = mockMvc.perform(post("/api/v1/platform/organizations/" + orgId + "/resend-invite")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode resendJson = objectMapper.readTree(resendResult.getResponse().getContentAsString());
        String freshOtp = resendJson.get("activationOtp").asText();
        assertNotNull(freshOtp);
        assertEquals(6, freshOtp.length());

        // 4. Verify fresh OTP
        String verifyBody = objectMapper.writeValueAsString(java.util.Map.of(
                "email", email,
                "otpCode", freshOtp,
                "purpose", "ONBOARDING_SETUP"
        ));
        MvcResult verifyResult = mockMvc.perform(post("/api/v1/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody))
                .andExpect(status().isOk())
                .andReturn();

        String resetToken = objectMapper.readTree(verifyResult.getResponse().getContentAsString())
                .get("resetToken").asText();

        // 5. Complete password setup -> automatically activates organization
        String resetBody = objectMapper.writeValueAsString(java.util.Map.of(
                "email", email,
                "resetToken", resetToken,
                "newPassword", "NewStrongPass@123"
        ));
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody))
                .andExpect(status().isOk());

        Organization activatedOrg = organizationRepository.findById(orgId).orElseThrow();
        assertEquals(OrganizationStatus.ACTIVE, activatedOrg.getStatus());

        // 5b. Login as the newly activated School Head -> verify ALL 9 enabled apps are authorized
        String loginBody = objectMapper.writeValueAsString(java.util.Map.of(
                "usernameOrEmail", email,
                "password", "NewStrongPass@123",
                "authScope", "SCHOOL"
        ));
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        JsonNode authorizedAppsNode = loginJson.get("authorizedApplications");
        assertNotNull(authorizedAppsNode);
        assertEquals(9, authorizedAppsNode.size(), "School Head must receive all 9 platform-enabled applications");

        // 6. Resending invite after activation is rejected (400 Bad Request)
        mockMvc.perform(post("/api/v1/platform/organizations/" + orgId + "/resend-invite")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isBadRequest());

        // 7. Resending invite for SUSPENDED organization is rejected (400 Bad Request)
        activatedOrg.setStatus(OrganizationStatus.SUSPENDED);
        organizationRepository.save(activatedOrg);

        mockMvc.perform(post("/api/v1/platform/organizations/" + orgId + "/resend-invite")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isBadRequest());
    }
}
