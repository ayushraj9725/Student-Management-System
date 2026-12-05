package com.student.management.platform.service;

import com.student.management.exception.BadRequestException;
import com.student.management.iam.user.entity.User;
import com.student.management.iam.user.repository.UserRepository;
import com.student.management.platform.dto.request.AcceptOperatorInviteRequest;
import com.student.management.platform.dto.request.InviteOperatorRequest;
import com.student.management.platform.dto.response.OperatorResponse;
import com.student.management.platform.entity.PlatformOperatorInvitation;
import com.student.management.platform.repository.PlatformOperatorInvitationRepository;
import com.student.management.platform.service.impl.PlatformOperatorServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlatformOperatorServiceTest {

    @Mock
    private PlatformOperatorInvitationRepository invitationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private PlatformOperatorServiceImpl platformOperatorService;

    private InviteOperatorRequest validRequest;

    @BeforeEach
    void setUp() {
        validRequest = InviteOperatorRequest.builder()
                .fullName("Riya Sharma")
                .email("riya.onboarding@myschoolcare.in")
                .role("ONBOARDING_SPECIALIST")
                .phoneNumber("+919876543210")
                .build();
    }

    @Test
    @DisplayName("Should successfully issue operator invitation with hashed token")
    void inviteOperator_success() {
        when(userRepository.existsByEmailIgnoreCase("riya.onboarding@myschoolcare.in")).thenReturn(false);
        when(invitationRepository.findByEmailIgnoreCase("riya.onboarding@myschoolcare.in")).thenReturn(Optional.empty());

        when(invitationRepository.save(any(PlatformOperatorInvitation.class))).thenAnswer(invocation -> {
            PlatformOperatorInvitation inv = invocation.getArgument(0);
            inv.setId(101L);
            return inv;
        });

        OperatorResponse response = platformOperatorService.inviteOperator(validRequest, "superadmin");

        assertNotNull(response);
        assertEquals(101L, response.getId());
        assertEquals("riya.onboarding@myschoolcare.in", response.getEmail());
        assertEquals("ONBOARDING_SPECIALIST", response.getRole());
        assertEquals("INVITED", response.getStatus());
        assertTrue(response.isPendingInvite());
        assertNotNull(response.getInvitationToken());
        assertEquals(64, response.getInvitationToken().length()); // 32-byte hex string

        verify(invitationRepository, times(1)).save(any(PlatformOperatorInvitation.class));
    }

    @Test
    @DisplayName("Should reject invitation when requested role is invalid")
    void inviteOperator_invalidRole_throwsBadRequest() {
        InviteOperatorRequest invalidRoleReq = InviteOperatorRequest.builder()
                .fullName("Test User")
                .email("test@myschoolcare.in")
                .role("INVALID_ROLE")
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                platformOperatorService.inviteOperator(invalidRoleReq, "superadmin")
        );

        assertTrue(ex.getMessage().contains("Invalid platform role"));
        verify(invitationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject invitation if user already registered")
    void inviteOperator_duplicateUser_throwsBadRequest() {
        when(userRepository.existsByEmailIgnoreCase("riya.onboarding@myschoolcare.in")).thenReturn(true);

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                platformOperatorService.inviteOperator(validRequest, "superadmin")
        );

        assertTrue(ex.getMessage().contains("already exists with email"));
        verify(invitationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should retrieve combined list of active operators and pending invites")
    void getAllOperators_returnsMergedList() {
        User superAdmin = User.builder()
                .id(1L)
                .username("superadmin")
                .email("superadmin@myschoolcare.in")
                .fullName("Root Admin")
                .role("PLATFORM_SUPER_ADMIN")
                .isSuperAdmin(true)
                .build();

        PlatformOperatorInvitation pendingInvite = PlatformOperatorInvitation.builder()
                .id(202L)
                .fullName("Arjun Nair")
                .email("arjun.ops@myschoolcare.in")
                .role("SUPPORT_ENGINEER")
                .status("INVITED")
                .build();

        when(userRepository.findPlatformUsers(any())).thenReturn(List.of(superAdmin));
        when(invitationRepository.findByStatus("INVITED")).thenReturn(List.of(pendingInvite));

        List<OperatorResponse> operators = platformOperatorService.getAllOperators();

        assertNotNull(operators);
        assertEquals(2, operators.size());

        // First is Super Admin (sorted to top)
        assertEquals("Root Admin", operators.get(0).getFullName());
        assertEquals("ACTIVE", operators.get(0).getStatus());
        assertFalse(operators.get(0).isPendingInvite());

        // Second is pending invite
        assertEquals("Arjun Nair", operators.get(1).getFullName());
        assertEquals("INVITED", operators.get(1).getStatus());
        assertTrue(operators.get(1).isPendingInvite());
    }

    @Test
    @DisplayName("Should revoke active pending invitation")
    void revokeInvitation_success() {
        PlatformOperatorInvitation invite = PlatformOperatorInvitation.builder()
                .id(50L)
                .email("revoke.me@myschoolcare.in")
                .status("INVITED")
                .build();

        when(invitationRepository.findById(50L)).thenReturn(Optional.of(invite));

        platformOperatorService.revokeInvitation(50L);

        assertEquals("REVOKED", invite.getStatus());
        verify(invitationRepository, times(1)).save(invite);
    }

    @Test
    @DisplayName("Should accept valid invitation and create user account")
    void acceptInvitation_success() {
        String rawToken = "abcdef1234567890abcdef1234567890";
        // SHA-256 calculation for test mock lookup
        PlatformOperatorInvitation invite = PlatformOperatorInvitation.builder()
                .id(88L)
                .fullName("Priya Menon")
                .email("priya.billing@myschoolcare.in")
                .role("BILLING_OPERATIONS")
                .status("INVITED")
                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                .build();

        when(invitationRepository.findByTokenHash(anyString())).thenReturn(Optional.of(invite));
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(passwordEncoder.encode("SecurePass@2026")).thenReturn("hashedPass123");

        AcceptOperatorInviteRequest acceptReq = AcceptOperatorInviteRequest.builder()
                .token(rawToken)
                .password("SecurePass@2026")
                .confirmPassword("SecurePass@2026")
                .build();

        platformOperatorService.acceptInvitation(acceptReq);

        assertEquals("ACCEPTED", invite.getStatus());
        assertNotNull(invite.getAcceptedAt());

        verify(userRepository, times(1)).save(argThat(u ->
                "priya.billing@myschoolcare.in".equals(u.getEmail()) &&
                "BILLING_OPERATIONS".equals(u.getRole()) &&
                "hashedPass123".equals(u.getPassword())
        ));
    }

    @Test
    @DisplayName("Should reject invitation acceptance when passwords do not match")
    void acceptInvitation_mismatchedPassword_throwsBadRequest() {
        AcceptOperatorInviteRequest mismatchReq = AcceptOperatorInviteRequest.builder()
                .token("anyToken")
                .password("Pass1")
                .confirmPassword("Pass2")
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                platformOperatorService.acceptInvitation(mismatchReq)
        );

        assertTrue(ex.getMessage().contains("Passwords do not match"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should prevent deleting root superadmin account")
    void removeOperator_rootSuperadmin_throwsBadRequest() {
        User rootAdmin = User.builder()
                .id(1L)
                .username("superadmin")
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(rootAdmin));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                platformOperatorService.removeOperator(1L, "anotherAdmin")
        );

        assertTrue(ex.getMessage().contains("Root platform superadmin cannot be removed"));
        verify(userRepository, never()).delete(any());
    }
}
