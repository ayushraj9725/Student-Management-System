package com.student.management.platform;

import com.student.management.applications.service.ApplicationEntitlementService;
import com.student.management.exception.BadRequestException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.entity.Membership;
import com.student.management.iam.entity.Role;
import com.student.management.iam.repository.MemberRoleMappingRepository;
import com.student.management.iam.repository.MembershipRepository;
import com.student.management.iam.repository.RoleRepository;
import com.student.management.iam.service.OtpService;
import com.student.management.iam.user.entity.User;
import com.student.management.iam.user.repository.UserRepository;
import com.student.management.platform.dto.request.CreateOrganizationRequest;
import com.student.management.platform.dto.request.UpdateOrganizationApplicationsRequest;
import com.student.management.platform.dto.response.ApplicationModuleCatalogDto;
import com.student.management.platform.dto.response.OrganizationResponse;
import com.student.management.platform.entity.Organization;
import com.student.management.platform.entity.SubscriptionPlan;
import com.student.management.platform.enums.OrganizationStatus;
import com.student.management.platform.mapper.OrganizationMapper;
import com.student.management.platform.mapper.SubscriptionPlanMapper;
import com.student.management.platform.repository.OrganizationRepository;
import com.student.management.platform.repository.SubscriptionPlanRepository;
import com.student.management.platform.service.impl.PlatformServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlatformAdminServiceTest {

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private OrganizationMapper organizationMapper;

    @Mock
    private SubscriptionPlanMapper subscriptionPlanMapper;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private MemberRoleMappingRepository memberRoleMappingRepository;

    @Mock
    private OtpService otpService;

    @Mock
    private ApplicationEntitlementService applicationEntitlementService;

    @Mock
    private org.springframework.context.ApplicationEventPublisher events;

    @InjectMocks
    private PlatformServiceImpl platformService;

    private Organization testOrg;
    private SubscriptionPlan testPlan;

    @BeforeEach
    void setUp() {
        testPlan = SubscriptionPlan.builder()
                .id(1L)
                .name("ENTERPRISE")
                .maxStudents(5000)
                .maxStaff(500)
                .build();

        testOrg = Organization.builder()
                .id(10L)
                .name("Greenwood High International")
                .slug("greenwood")
                .planId(1L)
                .status(OrganizationStatus.ACTIVE)
                .contactEmail("contact@greenwood.edu")
                .enabledApplications(new HashSet<>(Arrays.asList("STUDENT_MANAGEMENT", "IAM_GOVERNANCE")))
                .build();
    }

    @Test
    @DisplayName("Platform Super Admin: Successfully update entitled applications for a tenant")
    void testUpdateOrganizationApplications_Success() {
        when(organizationRepository.findById(10L)).thenReturn(Optional.of(testOrg));
        when(subscriptionPlanRepository.findById(1L)).thenReturn(Optional.of(testPlan));
        when(organizationRepository.save(any(Organization.class))).thenAnswer(inv -> inv.getArgument(0));

        Set<String> newApps = new HashSet<>(Arrays.asList("STUDENT_MANAGEMENT", "ATTENDANCE", "EXAMINATION", "FINANCE"));
        UpdateOrganizationApplicationsRequest request = new UpdateOrganizationApplicationsRequest(newApps);

        OrganizationResponse expectedResponse = OrganizationResponse.builder()
                .id(10L)
                .name("Greenwood High International")
                .slug("greenwood")
                .planName("ENTERPRISE")
                .status(OrganizationStatus.ACTIVE)
                .enabledApplications(newApps)
                .build();

        when(organizationMapper.toResponse(any(Organization.class), eq("ENTERPRISE"))).thenReturn(expectedResponse);

        OrganizationResponse response = platformService.updateOrganizationApplications(10L, request);

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals(4, response.getEnabledApplications().size());
        assertTrue(response.getEnabledApplications().contains("ATTENDANCE"));
        assertTrue(response.getEnabledApplications().contains("EXAMINATION"));
        assertTrue(response.getEnabledApplications().contains("FINANCE"));

        verify(organizationRepository, times(1)).save(testOrg);
        assertEquals(newApps, testOrg.getEnabledApplications());
    }

    @Test
    @DisplayName("Platform Super Admin: Updating non-existent organization throws ResourceNotFoundException")
    void testUpdateOrganizationApplications_NotFound() {
        when(organizationRepository.findById(999L)).thenReturn(Optional.empty());

        UpdateOrganizationApplicationsRequest request = new UpdateOrganizationApplicationsRequest(
                new HashSet<>(Collections.singletonList("STUDENT_MANAGEMENT"))
        );

        assertThrows(ResourceNotFoundException.class, () ->
                platformService.updateOrganizationApplications(999L, request)
        );

        verify(organizationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Catalog Directory: Returns all available modules and strictly excludes PLATFORM_CONTROL")
    void testGetApplicationCatalog_ExcludesPlatformControl() {
        List<ApplicationModuleCatalogDto> catalog = platformService.getApplicationCatalog();

        assertNotNull(catalog);
        assertEquals(11, catalog.size(), "Catalog should contain exactly 11 tenant-operable modules");

        // Verify PLATFORM_CONTROL is never offered to school tenants
        boolean hasPlatformControl = catalog.stream().anyMatch(m -> "PLATFORM_CONTROL".equals(m.getCode()));
        assertFalse(hasPlatformControl, "PLATFORM_CONTROL must never be in tenant application catalog");

        // Verify core modules exist
        Set<String> codes = new HashSet<>();
        catalog.forEach(m -> codes.add(m.getCode()));
        assertTrue(codes.contains("STUDENT_MANAGEMENT"));
        assertTrue(codes.contains("ADMISSIONS"));
        assertTrue(codes.contains("STAFF_MANAGEMENT"));
        assertTrue(codes.contains("ACADEMIC_MANAGEMENT"));
        assertTrue(codes.contains("ATTENDANCE"));
        assertTrue(codes.contains("FEES_FINANCE"));
        assertTrue(codes.contains("EXAMINATIONS"));
        assertTrue(codes.contains("LIBRARY"));
        assertTrue(codes.contains("COMMUNICATION"));
        assertTrue(codes.contains("REPORTS_ANALYTICS"));
        assertTrue(codes.contains("IAM_GOVERNANCE"));
    }

    @Test
    @DisplayName("Onboarding: Newly created organization starts in PENDING_ACTIVATION status")
    void testCreateOrganization_SetsPendingActivationStatus() {
        CreateOrganizationRequest request = CreateOrganizationRequest.builder()
                .name("Oxford Valley School")
                .slug("oxford-valley-school")
                .planId(1L)
                .contactEmail("principal@oxfordvalley.edu")
                .enabledApplications(new HashSet<>(Arrays.asList("IAM_GOVERNANCE", "STUDENT_MANAGEMENT")))
                .build();

        Organization mappedEntity = Organization.builder()
                .name("Oxford Valley School")
                .slug("oxford-valley-school")
                .planId(1L)
                .contactEmail("principal@oxfordvalley.edu")
                .status(OrganizationStatus.ACTIVE)
                .build();

        when(organizationRepository.existsBySlug("oxford-valley-school")).thenReturn(false);
        when(subscriptionPlanRepository.findById(1L)).thenReturn(Optional.of(testPlan));
        when(organizationMapper.toEntity(request)).thenReturn(mappedEntity);
        when(organizationRepository.save(any(Organization.class))).thenAnswer(inv -> {
            Organization org = inv.getArgument(0);
            org.setId(99L);
            return org;
        });
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("principal@oxfordvalley.edu")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-temp-pass");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(500L);
            return u;
        });
        when(membershipRepository.findByUserIdAndOrganizationId(500L, 99L)).thenReturn(Optional.empty());
        when(membershipRepository.save(any(Membership.class))).thenAnswer(inv -> {
            Membership m = inv.getArgument(0);
            m.setId(600L);
            return m;
        });
        when(roleRepository.findByNameAndOrganizationIdIsNull("SCHOOL_ADMIN"))
                .thenReturn(Optional.of(Role.builder().id(1L).name("SCHOOL_ADMIN").build()));
        when(memberRoleMappingRepository.existsByMembershipIdAndRoleId(600L, 1L)).thenReturn(false);
        when(otpService.generateAndSendOtp("principal@oxfordvalley.edu", "ONBOARDING_SETUP")).thenReturn("123456");
        when(organizationMapper.toResponse(any(Organization.class), eq("ENTERPRISE"))).thenAnswer(inv -> {
            Organization org = inv.getArgument(0);
            return OrganizationResponse.builder()
                    .id(org.getId())
                    .name(org.getName())
                    .slug(org.getSlug())
                    .status(org.getStatus())
                    .contactEmail(org.getContactEmail())
                    .build();
        });

        OrganizationResponse response = platformService.createOrganization(request);

        assertNotNull(response);
        assertEquals(OrganizationStatus.PENDING_ACTIVATION, response.getStatus());
        assertEquals("123456", response.getActivationOtp());
        verify(otpService).generateAndSendOtp("principal@oxfordvalley.edu", "ONBOARDING_SETUP");
        assertEquals(Set.of("IAM_GOVERNANCE", "STUDENT_MANAGEMENT"),
                org.mockito.Mockito.mockingDetails(organizationRepository).getInvocations().stream()
                        .filter(i -> i.getMethod().getName().equals("save"))
                        .map(i -> ((Organization) i.getArgument(0)).getEnabledApplicationCodes())
                        .findFirst().orElseThrow());
    }

    @Test
    @DisplayName("Onboarding: Rejected when no application is selected (no implicit default)")
    void testCreateOrganization_WithoutApplications_IsRejected() {
        CreateOrganizationRequest request = CreateOrganizationRequest.builder()
                .name("Oxford Valley School")
                .slug("oxford-valley-school")
                .planId(1L)
                .contactEmail("principal@oxfordvalley.edu")
                .build();
        when(organizationRepository.existsBySlug("oxford-valley-school")).thenReturn(false);
        when(subscriptionPlanRepository.findById(1L)).thenReturn(Optional.of(testPlan));

        assertThrows(com.student.management.exception.BadRequestException.class,
                () -> platformService.createOrganization(request));
        verify(organizationRepository, never()).save(any(Organization.class));
    }

    @Test
    @DisplayName("Organization: no implicit default applications when none are entitled")
    void testOrganization_EmptyEnabledApplications_StaysEmpty() {
        Organization org = new Organization("School", "school", 1L, OrganizationStatus.ACTIVE, "a@b.edu");
        assertTrue(org.getEnabledApplicationCodes().isEmpty());
        org.setEnabledApplications(new HashSet<>());
        assertTrue(org.getEnabledApplicationCodes().isEmpty());
    }

    @Test
    @DisplayName("Resend Invite: Succeeds for PENDING_ACTIVATION organization")
    void testResendOnboardingInvite_PendingActivation_Success() {
        testOrg.setStatus(OrganizationStatus.PENDING_ACTIVATION);
        when(organizationRepository.findById(10L)).thenReturn(Optional.of(testOrg));
        when(otpService.generateAndSendOtp("contact@greenwood.edu", "ONBOARDING_SETUP")).thenReturn("654321");
        when(subscriptionPlanRepository.findById(1L)).thenReturn(Optional.of(testPlan));
        when(organizationMapper.toResponse(testOrg, "ENTERPRISE")).thenReturn(
                OrganizationResponse.builder()
                        .id(10L)
                        .name("Greenwood High International")
                        .status(OrganizationStatus.PENDING_ACTIVATION)
                        .contactEmail("contact@greenwood.edu")
                        .build()
        );

        OrganizationResponse response = platformService.resendOnboardingInvite(10L);

        assertNotNull(response);
        assertEquals("654321", response.getActivationOtp());
        verify(otpService).generateAndSendOtp("contact@greenwood.edu", "ONBOARDING_SETUP");
    }

    @Test
    @DisplayName("Resend Invite: Rejects SUSPENDED organization with BadRequestException")
    void testResendOnboardingInvite_Suspended_ThrowsBadRequest() {
        testOrg.setStatus(OrganizationStatus.SUSPENDED);
        when(organizationRepository.findById(10L)).thenReturn(Optional.of(testOrg));

        assertThrows(BadRequestException.class, () -> platformService.resendOnboardingInvite(10L));
        verify(otpService, never()).generateAndSendOtp(anyString(), anyString());
    }

    @Test
    @DisplayName("Resend Invite: Rejects ACTIVE organization with BadRequestException")
    void testResendOnboardingInvite_Active_ThrowsBadRequest() {
        testOrg.setStatus(OrganizationStatus.ACTIVE);
        when(organizationRepository.findById(10L)).thenReturn(Optional.of(testOrg));

        assertThrows(BadRequestException.class, () -> platformService.resendOnboardingInvite(10L));
        verify(otpService, never()).generateAndSendOtp(anyString(), anyString());
    }
}
