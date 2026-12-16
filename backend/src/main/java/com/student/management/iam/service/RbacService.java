package com.student.management.iam.service;

import com.student.management.iam.dto.request.CreateGroupRequest;
import com.student.management.iam.dto.request.CreateRoleRequest;
import com.student.management.iam.dto.request.CreateStaffUserRequest;
import com.student.management.iam.dto.request.UpdateMembershipStatusRequest;
import com.student.management.iam.dto.response.MemberPermissionSummaryResponse;
import com.student.management.iam.dto.response.PermissionResponse;
import com.student.management.iam.dto.response.RoleResponse;
import com.student.management.iam.dto.response.SchoolGroupResponse;

import java.util.List;

/**
 * Public service interface for Role-Based Access Control, staff provisioning, departments, and effective capability resolutions.
 */
public interface RbacService {

    List<PermissionResponse> getAllPermissions();

    List<PermissionResponse> getPermissionsForOrganization(Long orgId);

    List<RoleResponse> getRoles(Long orgId);

    RoleResponse createCustomRole(Long orgId, CreateRoleRequest request);

    RoleResponse updateCustomRole(Long orgId, Long roleId, CreateRoleRequest request);

    List<SchoolGroupResponse> getGroups(Long orgId);

    SchoolGroupResponse createGroup(Long orgId, CreateGroupRequest request);

    void assignRolesToGroup(Long orgId, Long groupId, List<Long> roleIds);

    void assignGroupsToMember(Long orgId, Long membershipId, List<Long> groupIds);

    void assignRolesToMember(Long orgId, Long membershipId, List<Long> roleIds);

    MemberPermissionSummaryResponse getMemberPermissionSummary(Long membershipId);

    MemberPermissionSummaryResponse getMemberPermissionSummary(Long orgId, Long membershipId);

    List<MemberPermissionSummaryResponse> getMembershipsByStatus(Long orgId, com.student.management.iam.enums.MembershipStatus status);

    MemberPermissionSummaryResponse approveStaffMembership(Long orgId, Long membershipId, Long approvedByUserId, List<Long> roleIds, List<Long> groupIds);

    MemberPermissionSummaryResponse rejectStaffMembership(Long orgId, Long membershipId);

    MemberPermissionSummaryResponse provisionStaffUser(Long orgId, CreateStaffUserRequest request);

    MemberPermissionSummaryResponse updateMembershipStatus(Long orgId, Long membershipId, UpdateMembershipStatusRequest request);
}
