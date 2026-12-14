package com.student.management.iam.controller;

import com.student.management.iam.dto.request.*;
import com.student.management.iam.dto.response.MemberPermissionSummaryResponse;
import com.student.management.iam.dto.response.PermissionResponse;
import com.student.management.iam.dto.response.RoleResponse;
import com.student.management.iam.dto.response.SchoolGroupResponse;
import com.student.management.iam.service.RbacService;
import com.student.management.iam.user.entity.User;
import com.student.management.shared.context.TenantContextHolder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller exposing REST endpoints for School Staff RBAC, departments, and permission queries.
 */
@Slf4j
@RestController
@RequestMapping("${api.prefix:/api/v1}/iam")
@RequiredArgsConstructor
public class RbacController {

    private final RbacService rbacService;

    private Long resolveEffectiveOrgId(Long requestOrgId) {
        Long contextOrgId = TenantContextHolder.getTenantId();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isSuperAdmin = false;
        if (auth != null && auth.getPrincipal() instanceof User user) {
            isSuperAdmin = Boolean.TRUE.equals(user.getIsSuperAdmin())
                    || "PLATFORM_SUPER_ADMIN".equalsIgnoreCase(user.getRole());
        }
        if (!isSuperAdmin && contextOrgId != null) {
            return contextOrgId;
        }
        return requestOrgId != null ? requestOrgId : contextOrgId;
    }

    private Long requireEffectiveOrgId(Long requestOrgId) {
        Long activeOrgId = resolveEffectiveOrgId(requestOrgId);
        if (activeOrgId == null) {
            throw new IllegalArgumentException("Tenant context must be specified via header X-Tenant-ID or orgId query param.");
        }
        return activeOrgId;
    }

    private Long resolveAuthenticatedUserId() {
        var ctx = TenantContextHolder.getContext();
        if (ctx != null && ctx.userId() != null) {
            return ctx.userId();
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof User user) {
            return user.getId();
        }
        return null;
    }

    @GetMapping("/permissions")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<List<PermissionResponse>> getAllPermissions(@RequestParam(required = false) Long orgId) {
        Long activeOrgId = resolveEffectiveOrgId(orgId);
        if (activeOrgId != null) {
            log.debug("REST request to get tenant-scoped permissions for activeOrgId: {}", activeOrgId);
            return ResponseEntity.ok(rbacService.getPermissionsForOrganization(activeOrgId));
        }
        log.debug("REST request to get all system permissions");
        return ResponseEntity.ok(rbacService.getAllPermissions());
    }

    @GetMapping("/roles")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<List<RoleResponse>> getRoles(@RequestParam(required = false) Long orgId) {
        Long activeOrgId = resolveEffectiveOrgId(orgId);
        log.debug("REST request to get roles for activeOrgId: {}", activeOrgId);
        return ResponseEntity.ok(rbacService.getRoles(activeOrgId));
    }

    @PostMapping("/roles")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<RoleResponse> createCustomRole(
            @RequestParam(required = false) Long orgId,
            @Valid @RequestBody CreateRoleRequest request) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.info("REST request to create custom role '{}' for tenant ID: {}", request.getName(), activeOrgId);
        RoleResponse response = rbacService.createCustomRole(activeOrgId, request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PutMapping("/roles/{roleId}")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<RoleResponse> updateCustomRole(
            @PathVariable Long roleId,
            @RequestParam(required = false) Long orgId,
            @Valid @RequestBody CreateRoleRequest request) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.info("REST request to update custom role ID {} for tenant ID: {}", roleId, activeOrgId);
        return ResponseEntity.ok(rbacService.updateCustomRole(activeOrgId, roleId, request));
    }

    @GetMapping("/groups")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<List<SchoolGroupResponse>> getGroups(@RequestParam(required = false) Long orgId) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.debug("REST request to get school groups for tenant ID: {}", activeOrgId);
        return ResponseEntity.ok(rbacService.getGroups(activeOrgId));
    }

    @PostMapping("/groups")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<SchoolGroupResponse> createGroup(
            @RequestParam(required = false) Long orgId,
            @Valid @RequestBody CreateGroupRequest request) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.info("REST request to create school group '{}' for tenant ID: {}", request.getName(), activeOrgId);
        SchoolGroupResponse response = rbacService.createGroup(activeOrgId, request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping("/groups/{groupId}/roles")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<Void> assignRolesToGroup(
            @PathVariable Long groupId,
            @RequestParam(required = false) Long orgId,
            @Valid @RequestBody AssignIdsRequest request) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.info("REST request to assign roles {} to group ID: {} in tenant ID: {}", request.getIds(), groupId, activeOrgId);
        rbacService.assignRolesToGroup(activeOrgId, groupId, request.getIds());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/members/{memberId}/groups")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<Void> assignGroupsToMember(
            @PathVariable Long memberId,
            @RequestParam(required = false) Long orgId,
            @Valid @RequestBody AssignIdsRequest request) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.info("REST request to assign groups {} to member ID: {} in tenant ID: {}", request.getIds(), memberId, activeOrgId);
        rbacService.assignGroupsToMember(activeOrgId, memberId, request.getIds());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/members/{memberId}/roles")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<Void> assignRolesToMember(
            @PathVariable Long memberId,
            @RequestParam(required = false) Long orgId,
            @Valid @RequestBody AssignIdsRequest request) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.info("REST request to assign direct roles {} to member ID: {} in tenant ID: {}", request.getIds(), memberId, activeOrgId);
        rbacService.assignRolesToMember(activeOrgId, memberId, request.getIds());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/members/{memberId}/permissions")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<MemberPermissionSummaryResponse> getMemberPermissions(
            @PathVariable Long memberId,
            @RequestParam(required = false) Long orgId) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.debug("REST request to get effective permissions for member ID: {} in tenant ID: {}", memberId, activeOrgId);
        return ResponseEntity.ok(rbacService.getMemberPermissionSummary(activeOrgId, memberId));
    }

    @GetMapping({"/members", "/users"})
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<List<MemberPermissionSummaryResponse>> getMembers(
            @RequestParam(required = false) Long orgId,
            @RequestParam(required = false) com.student.management.iam.enums.MembershipStatus status) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.debug("REST request to get members for tenant ID: {} with status: {}", activeOrgId, status);
        return ResponseEntity.ok(rbacService.getMembershipsByStatus(activeOrgId, status));
    }

    @PostMapping({"/members", "/users"})
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<MemberPermissionSummaryResponse> provisionStaffUser(
            @RequestParam(required = false) Long orgId,
            @Valid @RequestBody CreateStaffUserRequest request) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.info("REST request to provision staff user '{}' for tenant ID: {}", request.getEmail(), activeOrgId);
        MemberPermissionSummaryResponse response = rbacService.provisionStaffUser(activeOrgId, request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PatchMapping("/members/{membershipId}/status")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<MemberPermissionSummaryResponse> updateMembershipStatus(
            @PathVariable Long membershipId,
            @RequestParam(required = false) Long orgId,
            @Valid @RequestBody UpdateMembershipStatusRequest request) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.info("REST request to update status of membership ID: {} to {} in tenant ID: {}",
                membershipId, request.getStatus(), activeOrgId);
        MemberPermissionSummaryResponse response = rbacService.updateMembershipStatus(activeOrgId, membershipId, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/members/{memberId}/approve")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<MemberPermissionSummaryResponse> approveMember(
            @PathVariable Long memberId,
            @RequestParam(required = false) Long orgId,
            @RequestBody(required = false) com.student.management.iam.dto.request.ApproveStaffRequest request) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.info("REST request to approve member ID: {} in tenant ID: {}", memberId, activeOrgId);
        List<Long> roleIds = request != null ? request.getRoleIds() : null;
        List<Long> groupIds = request != null ? request.getGroupIds() : null;
        Long approverId = resolveAuthenticatedUserId();
        return ResponseEntity.ok(rbacService.approveStaffMembership(activeOrgId, memberId, approverId, roleIds, groupIds));
    }

    @PostMapping("/members/{memberId}/reject")
    @PreAuthorize("@perm.has('rbac:manage')")
    public ResponseEntity<MemberPermissionSummaryResponse> rejectMember(
            @PathVariable Long memberId,
            @RequestParam(required = false) Long orgId) {
        Long activeOrgId = requireEffectiveOrgId(orgId);
        log.info("REST request to reject member ID: {} in tenant ID: {}", memberId, activeOrgId);
        return ResponseEntity.ok(rbacService.rejectStaffMembership(activeOrgId, memberId));
    }
}
