package com.student.management.iam.service;

import com.student.management.communication.api.AudienceTargetType;
import com.student.management.communication.api.NotificationDispatchPort;
import com.student.management.communication.api.NotificationRequest;
import com.student.management.iam.dto.request.UpdateMembershipStatusRequest;
import com.student.management.iam.entity.Membership;
import com.student.management.iam.entity.Role;
import com.student.management.iam.entity.SchoolGroup;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.repository.*;
import com.student.management.iam.service.impl.IamNotifier;
import com.student.management.iam.service.impl.RbacServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * IAM access changes tell the affected person, exactly once per real change, and a notification
 * failure never undoes the access change.
 */
class IamNotificationTest {
    private static final Long ORG = 10L;
    private static final Long MEMBERSHIP = 501L;
    private static final Long USER = 101L;

    private final MembershipRepository memberships = mock(MembershipRepository.class);
    private final MemberRoleMappingRepository memberRoles = mock(MemberRoleMappingRepository.class);
    private final MembershipGroupMappingRepository memberGroups = mock(MembershipGroupMappingRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final SchoolGroupRepository groups = mock(SchoolGroupRepository.class);
    private final NotificationDispatchPort port = mock(NotificationDispatchPort.class);
    private RbacServiceImpl service;
    private Membership membership;

    @BeforeEach
    void setUp() {
        service = new RbacServiceImpl(mock(PermissionRepository.class), roles, mock(RolePermissionRepository.class),
                groups, memberships, memberGroups, mock(GroupRoleMappingRepository.class), memberRoles,
                null, null, null, null, null, null, new IamNotifier(port));
        membership = Membership.builder().id(MEMBERSHIP).userId(USER).organizationId(ORG)
                .status(MembershipStatus.ACTIVE).build();
        when(memberships.findByIdAndOrganizationId(MEMBERSHIP, ORG)).thenReturn(Optional.of(membership));
        when(memberships.findById(MEMBERSHIP)).thenReturn(Optional.of(membership));
        when(memberships.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private NotificationRequest sent() {
        var captor = ArgumentCaptor.forClass(NotificationRequest.class);
        verify(port).dispatch(captor.capture());
        return captor.getValue();
    }

    private void swallow(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ignored) {
            // the summary lookup after the change needs repositories this test does not provide
        }
    }

    @Test
    void newRoleNotifiesTheMemberOnlyWhenItWasReallyAdded() {
        Role role = Role.builder().id(7L).organizationId(ORG).name("Coordinator").build();
        when(roles.findById(7L)).thenReturn(Optional.of(role));
        when(memberRoles.existsByMembershipIdAndRoleId(MEMBERSHIP, 7L)).thenReturn(false, true);
        service.assignRolesToMember(ORG, MEMBERSHIP, List.of(7L));
        var request = sent();
        assertEquals("IAM_ROLE_ASSIGNED", request.eventCode());
        assertEquals(ORG, request.organizationId());
        assertEquals(AudienceTargetType.INDIVIDUAL_USERS, request.audience().targetType());
        assertEquals(List.of(USER), request.audience().targetIds());
        assertTrue(request.message().contains("Coordinator"));
        assertTrue(request.syncExternal());
        service.assignRolesToMember(ORG, MEMBERSHIP, List.of(7L));
        verifyNoMoreInteractions(port);
    }

    @Test
    void newGroupNotifiesTheMemberOnlyWhenItWasReallyAdded() {
        SchoolGroup group = new SchoolGroup(ORG, "Science", null);
        when(groups.findById(3L)).thenReturn(Optional.of(group));
        when(memberGroups.existsByMembershipIdAndGroupId(MEMBERSHIP, 3L)).thenReturn(false, true);
        service.assignGroupsToMember(ORG, MEMBERSHIP, List.of(3L));
        assertTrue(sent().message().contains("Science"));
        service.assignGroupsToMember(ORG, MEMBERSHIP, List.of(3L));
        verifyNoMoreInteractions(port);
    }

    @Test
    void approvalAndReactivationUseTheMembershipEvent() {
        membership.setStatus(MembershipStatus.PENDING_APPROVAL);
        swallow(() -> service.updateMembershipStatus(ORG, MEMBERSHIP, status(MembershipStatus.ACTIVE)));
        assertEquals("IAM_MEMBERSHIP_STATUS_CHANGED", sent().eventCode());
        clearInvocations(port);
        membership.setStatus(MembershipStatus.SUSPENDED);
        swallow(() -> service.updateMembershipStatus(ORG, MEMBERSHIP, status(MembershipStatus.ACTIVE)));
        assertTrue(sent().message().contains("reactivated"));
    }

    @Test
    void otherStatusChangesAndRepeatsStaySilent() {
        swallow(() -> service.updateMembershipStatus(ORG, MEMBERSHIP, status(MembershipStatus.ACTIVE)));
        swallow(() -> service.updateMembershipStatus(ORG, MEMBERSHIP, status(MembershipStatus.SUSPENDED)));
        swallow(() -> service.updateMembershipStatus(ORG, MEMBERSHIP, status(MembershipStatus.REJECTED)));
        verifyNoInteractions(port);
    }

    @Test
    void staffApprovalNotifiesOnceAndNotForAnAlreadyActiveMember() {
        membership.setStatus(MembershipStatus.PENDING_APPROVAL);
        swallow(() -> service.approveStaffMembership(ORG, MEMBERSHIP, 1L, null, null));
        assertEquals("Account approved", sent().title());
        clearInvocations(port);
        swallow(() -> service.approveStaffMembership(ORG, MEMBERSHIP, 1L, null, null));
        verifyNoInteractions(port);
    }

    @Test
    void newStaffGetAnInAppWelcomeWithoutADuplicateEmail() {
        var request = com.student.management.iam.dto.request.CreateStaffUserRequest.builder().fullName("Asha Rao")
                .email("asha@school.edu").username("asha_r").provisionMode("INSTANT").password("Secr3t123!").build();
        var orgs = mock(com.student.management.platform.repository.OrganizationRepository.class);
        var users = mock(com.student.management.iam.user.repository.UserRepository.class);
        var school = com.student.management.platform.entity.Organization.builder().id(ORG).name("Delhi Public").build();
        when(orgs.existsById(ORG)).thenReturn(true);
        when(orgs.findById(ORG)).thenReturn(Optional.of(school));
        when(users.save(any())).thenReturn(com.student.management.iam.user.entity.User.builder().id(USER)
                .username("asha_r").email("asha@school.edu").password("x").build());
        var encoder = mock(org.springframework.security.crypto.password.PasswordEncoder.class);
        when(encoder.encode(any())).thenReturn("x");
        var provisioning = new RbacServiceImpl(mock(PermissionRepository.class), roles,
                mock(RolePermissionRepository.class), groups, memberships, memberGroups,
                mock(GroupRoleMappingRepository.class), memberRoles, null, users, encoder, null, orgs, null,
                new IamNotifier(port));
        swallow(() -> provisioning.provisionStaffUser(ORG, request));
        var sent = sent();
        assertEquals("Welcome", sent.title());
        assertFalse(sent.syncExternal(), "the invitation email already covers email");
        assertTrue(sent.message().contains("Delhi Public"));
    }

    @Test
    void aBrokenNotificationNeverBlocksTheAccessChange() {
        doThrow(new IllegalStateException("queue is down")).when(port).dispatch(any());
        Role role = Role.builder().id(7L).organizationId(ORG).name("Coordinator").build();
        when(roles.findById(7L)).thenReturn(Optional.of(role));
        assertDoesNotThrow(() -> service.assignRolesToMember(ORG, MEMBERSHIP, List.of(7L)));
        verify(memberRoles).save(any());
    }

    private UpdateMembershipStatusRequest status(MembershipStatus status) {
        return UpdateMembershipStatusRequest.builder().status(status).build();
    }
}
