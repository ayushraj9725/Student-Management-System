package com.student.management.iam.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.DuplicateResourceException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.dto.request.CreateGroupRequest;
import com.student.management.iam.dto.request.CreateRoleRequest;
import com.student.management.iam.dto.request.CreateStaffUserRequest;
import com.student.management.iam.dto.request.UpdateMembershipStatusRequest;
import com.student.management.iam.dto.response.MemberPermissionSummaryResponse;
import com.student.management.iam.dto.response.PermissionResponse;
import com.student.management.iam.dto.response.RoleResponse;
import com.student.management.iam.dto.response.SchoolGroupResponse;
import com.student.management.iam.entity.*;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.mapper.RbacMapper;
import com.student.management.iam.repository.*;
import com.student.management.iam.service.OtpService;
import com.student.management.iam.service.RbacService;
import com.student.management.platform.repository.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Concrete service implementation for Role-Based Access Control and capability permissions resolution.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RbacServiceImpl implements RbacService {

    private final PermissionRepository permissionRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final SchoolGroupRepository schoolGroupRepository;
    private final MembershipRepository membershipRepository;
    private final MembershipGroupMappingRepository membershipGroupMappingRepository;
    private final GroupRoleMappingRepository groupRoleMappingRepository;
    private final MemberRoleMappingRepository memberRoleMappingRepository;
    private final RbacMapper rbacMapper;
    private final com.student.management.iam.user.repository.UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final OrganizationRepository organizationRepository;
    private final com.student.management.iam.security.service.RbacAuthorizationService rbacAuthorizationService;
    private final IamNotifier notifier;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.student.management.applications.service.ApplicationEntitlementService applicationEntitlementService;

    private void evictOrgPermissionCache(Long orgId) {
        if (rbacAuthorizationService != null && orgId != null) {
            rbacAuthorizationService.evictOrg(orgId);
        }
        if (applicationEntitlementService != null && orgId != null) {
            applicationEntitlementService.evictOrgFlagsCache(orgId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PermissionResponse> getAllPermissions() {
        log.debug("Fetching all system capability permissions");
        return permissionRepository.findAll().stream()
                .map(this::toEnrichedPermissionResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PermissionResponse> getPermissionsForOrganization(Long orgId) {
        if (orgId == null) {
            return getAllPermissions();
        }
        Optional<com.student.management.platform.entity.Organization> orgOpt = organizationRepository.findById(orgId);
        if (orgOpt.isEmpty()) {
            log.warn("Cannot resolve organization ID {} for permission catalog. Returning empty list.", orgId);
            return Collections.emptyList();
        }

        Set<String> enabledApps = orgOpt.get().getEnabledApplicationCodes() != null
                ? orgOpt.get().getEnabledApplicationCodes()
                : Collections.emptySet();

        Set<String> availableModuleCodes = Arrays.stream(com.student.management.applications.registry.ApplicationModule.values())
                .filter(com.student.management.applications.registry.ApplicationModule::isAvailable)
                .map(com.student.management.applications.registry.ApplicationModule::getCode)
                .collect(Collectors.toSet());

        log.debug("Fetching tenant-scoped capability permissions for orgId={} (enabledApps={})", orgId, enabledApps);
        return permissionRepository.findAll().stream()
                .map(this::toEnrichedPermissionResponse)
                .filter(resp -> {
                    String appCode = resp.getApplicationCode();
                    if ("IAM_GOVERNANCE".equals(appCode)) {
                        return true;
                    }
                    return availableModuleCodes.contains(appCode) && enabledApps.contains(appCode);
                })
                .collect(Collectors.toList());
    }

    private PermissionResponse toEnrichedPermissionResponse(Permission permission) {
        PermissionResponse resp = rbacMapper.toResponse(permission);
        String code = permission.getCode();
        resp.setApplicationCode(com.student.management.iam.catalog.PermissionCatalog.resolveApplicationCode(code));
        resp.setApplicationTitle(com.student.management.iam.catalog.PermissionCatalog.resolveApplicationTitle(code));
        resp.setResource(com.student.management.iam.catalog.PermissionCatalog.resolveResource(code));
        resp.setAction(com.student.management.iam.catalog.PermissionCatalog.resolveAction(code));
        return resp;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleResponse> getRoles(Long orgId) {
        log.debug("Fetching roles for organization ID: {}", orgId);
        List<Role> roles = roleRepository.findAllByOrganizationIdIsNullOrOrganizationId(orgId);
        List<Long> roleIds = roles.stream().map(Role::getId).collect(Collectors.toList());

        List<RolePermission> rolePermissions = rolePermissionRepository.findAllByRoleIdIn(roleIds);
        Map<Long, List<Long>> roleToPermIds = rolePermissions.stream()
                .collect(Collectors.groupingBy(RolePermission::getRoleId,
                        Collectors.mapping(RolePermission::getPermissionId, Collectors.toList())));

        Map<Long, PermissionResponse> permResponseMap = permissionRepository.findAll().stream()
                .collect(Collectors.toMap(Permission::getId, this::toEnrichedPermissionResponse));

        return roles.stream().map(role -> {
            List<Long> permIds = roleToPermIds.getOrDefault(role.getId(), Collections.emptyList());
            List<PermissionResponse> assignedPerms = permIds.stream()
                    .map(permResponseMap::get)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());

            return RoleResponse.builder()
                    .id(role.getId())
                    .name(role.getName())
                    .description(role.getDescription())
                    .organizationId(role.getOrganizationId())
                    .isSystemTemplate(role.getOrganizationId() == null)
                    .permissions(assignedPerms)
                    .createdAt(role.getCreatedAt())
                    .updatedAt(role.getUpdatedAt())
                    .createdBy(role.getCreatedBy())
                    .updatedBy(role.getUpdatedBy())
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public RoleResponse createCustomRole(Long orgId, CreateRoleRequest request) {
        log.info("Creating custom role '{}' for organization ID: {}", request.getName(), orgId);
        if (roleRepository.findByNameAndOrganizationId(request.getName(), orgId).isPresent()) {
            throw new DuplicateResourceException("Role '" + request.getName() + "' already exists for this organization.");
        }

        Role role = rbacMapper.toEntity(request);
        role.setOrganizationId(orgId);
        Role savedRole = roleRepository.save(role);

        List<PermissionResponse> assignedPermissions = new ArrayList<>();
        Set<Long> uniquePermIds = request.getPermissionIds() != null
                ? new LinkedHashSet<>(request.getPermissionIds())
                : Collections.emptySet();
        for (Long permId : uniquePermIds) {
            Permission perm = permissionRepository.findById(permId)
                    .orElseThrow(() -> new ResourceNotFoundException("Permission ID " + permId + " does not exist."));
            if (!rolePermissionRepository.existsByRoleIdAndPermissionId(savedRole.getId(), perm.getId())) {
                rolePermissionRepository.save(new RolePermission(savedRole.getId(), perm.getId()));
            }
            assignedPermissions.add(rbacMapper.toResponse(perm));
        }

        log.info("Custom role '{}' created with ID: {}", savedRole.getName(), savedRole.getId());
        return RoleResponse.builder()
                .id(savedRole.getId())
                .name(savedRole.getName())
                .description(savedRole.getDescription())
                .organizationId(savedRole.getOrganizationId())
                .isSystemTemplate(false)
                .permissions(assignedPermissions)
                .createdAt(savedRole.getCreatedAt())
                .updatedAt(savedRole.getUpdatedAt())
                .createdBy(savedRole.getCreatedBy())
                .updatedBy(savedRole.getUpdatedBy())
                .build();
    }

    @Override
    @Transactional
    public RoleResponse updateCustomRole(Long orgId, Long roleId, CreateRoleRequest request) {
        log.info("Updating custom role ID {} for organization ID: {}", roleId, orgId);
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role ID " + roleId + " not found."));

        if (role.getOrganizationId() == null) {
            throw new com.student.management.exception.ForbiddenException(
                    "System template roles cannot be modified. Create or edit a custom school role instead.");
        }
        if (!role.getOrganizationId().equals(orgId)) {
            throw new ResourceNotFoundException("Role ID " + roleId + " not found in organization ID " + orgId);
        }

        Optional<Role> existingByName = roleRepository.findByNameAndOrganizationId(request.getName(), orgId);
        if (existingByName.isPresent() && !existingByName.get().getId().equals(roleId)) {
            throw new DuplicateResourceException("Role '" + request.getName() + "' already exists for this organization.");
        }

        role.setName(request.getName());
        role.setDescription(request.getDescription());
        Role savedRole = roleRepository.save(role);

        rolePermissionRepository.deleteAllByRoleId(savedRole.getId());
        List<PermissionResponse> assignedPermissions = new ArrayList<>();
        Set<Long> uniquePermIds = request.getPermissionIds() != null
                ? new LinkedHashSet<>(request.getPermissionIds())
                : Collections.emptySet();
        for (Long permId : uniquePermIds) {
            Permission perm = permissionRepository.findById(permId)
                    .orElseThrow(() -> new ResourceNotFoundException("Permission ID " + permId + " does not exist."));
            rolePermissionRepository.save(new RolePermission(savedRole.getId(), perm.getId()));
            assignedPermissions.add(rbacMapper.toResponse(perm));
        }

        evictOrgPermissionCache(orgId);

        return RoleResponse.builder()
                .id(savedRole.getId())
                .name(savedRole.getName())
                .description(savedRole.getDescription())
                .organizationId(savedRole.getOrganizationId())
                .isSystemTemplate(false)
                .permissions(assignedPermissions)
                .createdAt(savedRole.getCreatedAt())
                .updatedAt(savedRole.getUpdatedAt())
                .createdBy(savedRole.getCreatedBy())
                .updatedBy(savedRole.getUpdatedBy())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SchoolGroupResponse> getGroups(Long orgId) {
        log.debug("Fetching groups for organization ID: {}", orgId);
        List<SchoolGroup> groups = schoolGroupRepository.findAllByOrganizationId(orgId);
        return rbacMapper.toGroupResponseList(groups);
    }

    @Override
    @Transactional
    public SchoolGroupResponse createGroup(Long orgId, CreateGroupRequest request) {
        log.info("Creating school group '{}' for organization ID: {}", request.getName(), orgId);
        if (schoolGroupRepository.existsByOrganizationIdAndName(orgId, request.getName())) {
            throw new DuplicateResourceException("Department/Group '" + request.getName() + "' already exists in this organization.");
        }

        SchoolGroup group = rbacMapper.toEntity(request);
        group.setOrganizationId(orgId);
        SchoolGroup saved = schoolGroupRepository.save(group);

        log.info("School group '{}' created with ID: {}", saved.getName(), saved.getId());
        return rbacMapper.toResponse(saved);
    }

    private Membership findMembershipScoped(Long orgId, Long membershipId) {
        if (orgId != null) {
            return membershipRepository.findByIdAndOrganizationId(membershipId, orgId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Membership ID " + membershipId + " not found in organization ID " + orgId));
        }
        return membershipRepository.findById(membershipId)
                .orElseThrow(() -> new ResourceNotFoundException("Membership ID " + membershipId + " not found."));
    }

    @Override
    @Transactional
    public void assignRolesToGroup(Long orgId, Long groupId, List<Long> roleIds) {
        log.info("Assigning roles {} to group ID: {} in org ID: {}", roleIds, groupId, orgId);
        SchoolGroup group = (orgId != null
                ? schoolGroupRepository.findByIdAndOrganizationId(groupId, orgId)
                : schoolGroupRepository.findById(groupId))
                .orElseThrow(() -> new ResourceNotFoundException("School Group ID " + groupId + " not found."));

        if (roleIds == null || roleIds.isEmpty()) {
            return;
        }
        for (Long roleId : new LinkedHashSet<>(roleIds)) {
            Role role = roleRepository.findById(roleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Role ID " + roleId + " not found."));
            if (role.getOrganizationId() != null && !role.getOrganizationId().equals(group.getOrganizationId())) {
                throw new IllegalArgumentException("Cannot assign custom role from another organization.");
            }
            if (!groupRoleMappingRepository.existsByGroupIdAndRoleId(group.getId(), roleId)) {
                groupRoleMappingRepository.save(new GroupRoleMapping(group.getId(), roleId));
            }
        }
        evictOrgPermissionCache(group.getOrganizationId());
    }

    @Override
    @Transactional
    public void assignGroupsToMember(Long orgId, Long membershipId, List<Long> groupIds) {
        log.info("Assigning groups {} to membership ID: {} in org ID: {}", groupIds, membershipId, orgId);
        Membership member = findMembershipScoped(orgId, membershipId);

        if (groupIds == null || groupIds.isEmpty()) {
            return;
        }
        for (Long groupId : new LinkedHashSet<>(groupIds)) {
            SchoolGroup group = schoolGroupRepository.findById(groupId)
                    .orElseThrow(() -> new ResourceNotFoundException("School Group ID " + groupId + " not found."));
            if (!group.getOrganizationId().equals(member.getOrganizationId())) {
                throw new IllegalArgumentException("Cannot assign group from a different organization.");
            }
            if (!membershipGroupMappingRepository.existsByMembershipIdAndGroupId(membershipId, groupId)) {
                membershipGroupMappingRepository.save(new MembershipGroupMapping(membershipId, groupId));
                notifier.groupAssigned(member.getOrganizationId(), member.getUserId(), group.getName());
            }
        }
        evictOrgPermissionCache(member.getOrganizationId());
    }

    @Override
    @Transactional
    public void assignRolesToMember(Long orgId, Long membershipId, List<Long> roleIds) {
        log.info("Assigning direct roles {} to membership ID: {} in org ID: {}", roleIds, membershipId, orgId);
        Membership member = findMembershipScoped(orgId, membershipId);

        if (roleIds == null || roleIds.isEmpty()) {
            return;
        }
        for (Long roleId : new LinkedHashSet<>(roleIds)) {
            Role role = roleRepository.findById(roleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Role ID " + roleId + " not found."));
            if (role.getOrganizationId() != null && !role.getOrganizationId().equals(member.getOrganizationId())) {
                throw new IllegalArgumentException("Cannot assign custom role from another organization.");
            }
            if (!memberRoleMappingRepository.existsByMembershipIdAndRoleId(membershipId, roleId)) {
                memberRoleMappingRepository.save(new MemberRoleMapping(membershipId, roleId));
                notifier.roleAssigned(member.getOrganizationId(), member.getUserId(), role.getName());
            }
        }
        evictOrgPermissionCache(member.getOrganizationId());
    }

    @Override
    @Transactional(readOnly = true)
    public MemberPermissionSummaryResponse getMemberPermissionSummary(Long membershipId) {
        return getMemberPermissionSummary(null, membershipId);
    }

    @Override
    @Transactional(readOnly = true)
    public MemberPermissionSummaryResponse getMemberPermissionSummary(Long orgId, Long membershipId) {
        log.debug("Calculating effective permissions for membership ID: {} in org ID: {}", membershipId, orgId);
        Membership member = findMembershipScoped(orgId, membershipId);
        return buildMemberSummaries(Collections.singletonList(member)).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MemberPermissionSummaryResponse> getMembershipsByStatus(Long orgId, MembershipStatus status) {
        log.debug("Fetching memberships for org ID {} with status: {}", orgId, status);
        List<Membership> members = (status == null)
                ? membershipRepository.findAllByOrganizationId(orgId)
                : membershipRepository.findAllByOrganizationIdAndStatus(orgId, status);
        return buildMemberSummaries(members);
    }

    /**
     * Batch-builds permission summaries to avoid N+1 queries when listing organization members.
     */
    private List<MemberPermissionSummaryResponse> buildMemberSummaries(List<Membership> members) {
        if (members == null || members.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> membershipIds = members.stream().map(Membership::getId).collect(Collectors.toList());
        List<Long> userIds = members.stream().map(Membership::getUserId).distinct().collect(Collectors.toList());

        Map<Long, com.student.management.iam.user.entity.User> userMap = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(com.student.management.iam.user.entity.User::getId, u -> u));

        Map<Long, List<Long>> memberToDirectRoleIds = memberRoleMappingRepository.findAllByMembershipIdIn(membershipIds).stream()
                .collect(Collectors.groupingBy(MemberRoleMapping::getMembershipId,
                        Collectors.mapping(MemberRoleMapping::getRoleId, Collectors.toList())));

        Map<Long, List<Long>> memberToGroupIds = membershipGroupMappingRepository.findAllByMembershipIdIn(membershipIds).stream()
                .collect(Collectors.groupingBy(MembershipGroupMapping::getMembershipId,
                        Collectors.mapping(MembershipGroupMapping::getGroupId, Collectors.toList())));

        Set<Long> allGroupIds = memberToGroupIds.values().stream()
                .flatMap(Collection::stream)
                .collect(Collectors.toSet());
        Map<Long, SchoolGroup> groupMap = allGroupIds.isEmpty()
                ? Collections.emptyMap()
                : schoolGroupRepository.findAllById(allGroupIds).stream()
                        .collect(Collectors.toMap(SchoolGroup::getId, g -> g));

        Map<Long, List<Long>> groupToRoleIds = allGroupIds.isEmpty()
                ? Collections.emptyMap()
                : groupRoleMappingRepository.findAllByGroupIdIn(new ArrayList<>(allGroupIds)).stream()
                        .collect(Collectors.groupingBy(GroupRoleMapping::getGroupId,
                                Collectors.mapping(GroupRoleMapping::getRoleId, Collectors.toList())));

        Set<Long> allRoleIds = new HashSet<>();
        memberToDirectRoleIds.values().forEach(allRoleIds::addAll);
        groupToRoleIds.values().forEach(allRoleIds::addAll);

        Map<Long, Role> roleMap = allRoleIds.isEmpty()
                ? Collections.emptyMap()
                : roleRepository.findAllById(allRoleIds).stream()
                        .collect(Collectors.toMap(Role::getId, r -> r));

        Map<Long, List<Long>> roleToPermIds = allRoleIds.isEmpty()
                ? Collections.emptyMap()
                : rolePermissionRepository.findAllByRoleIdIn(new ArrayList<>(allRoleIds)).stream()
                        .collect(Collectors.groupingBy(RolePermission::getRoleId,
                                Collectors.mapping(RolePermission::getPermissionId, Collectors.toList())));

        Set<Long> allPermIds = roleToPermIds.values().stream()
                .flatMap(Collection::stream)
                .collect(Collectors.toSet());
        Map<Long, Permission> permMap = allPermIds.isEmpty()
                ? Collections.emptyMap()
                : permissionRepository.findAllById(allPermIds).stream()
                        .collect(Collectors.toMap(Permission::getId, p -> p));

        List<MemberPermissionSummaryResponse> results = new ArrayList<>(members.size());
        for (Membership member : members) {
            List<Long> directRoleIds = memberToDirectRoleIds.getOrDefault(member.getId(), Collections.emptyList());
            List<String> directRoleNames = directRoleIds.stream()
                    .map(roleMap::get)
                    .filter(Objects::nonNull)
                    .map(Role::getName)
                    .collect(Collectors.toList());

            List<Long> groupIds = memberToGroupIds.getOrDefault(member.getId(), Collections.emptyList());
            List<String> groupNames = groupIds.stream()
                    .map(groupMap::get)
                    .filter(Objects::nonNull)
                    .map(SchoolGroup::getName)
                    .collect(Collectors.toList());

            List<Long> groupRoleIds = groupIds.stream()
                    .flatMap(gid -> groupToRoleIds.getOrDefault(gid, Collections.emptyList()).stream())
                    .distinct()
                    .collect(Collectors.toList());
            List<String> groupRoleNames = groupRoleIds.stream()
                    .map(roleMap::get)
                    .filter(Objects::nonNull)
                    .map(Role::getName)
                    .collect(Collectors.toList());

            Set<Long> combinedRoleIds = new HashSet<>(directRoleIds);
            combinedRoleIds.addAll(groupRoleIds);

            Set<String> capabilityCodes = combinedRoleIds.stream()
                    .flatMap(rid -> roleToPermIds.getOrDefault(rid, Collections.emptyList()).stream())
                    .map(permMap::get)
                    .filter(Objects::nonNull)
                    .map(Permission::getCode)
                    .collect(Collectors.toSet());

            com.student.management.iam.user.entity.User user = userMap.get(member.getUserId());
            String fullName = user != null ? user.getFullName() : "Staff Member";
            String username = user != null ? user.getUsername() : "user-" + member.getUserId();
            String email = user != null && user.getEmail() != null ? user.getEmail() : "";

            results.add(MemberPermissionSummaryResponse.builder()
                    .membershipId(member.getId())
                    .userId(member.getUserId())
                    .fullName(fullName)
                    .username(username)
                    .email(email)
                    .organizationId(member.getOrganizationId())
                    .status(member.getStatus())
                    .directRoles(directRoleNames)
                    .groupNames(groupNames)
                    .groupInheritedRoles(groupRoleNames)
                    .effectivePermissions(capabilityCodes)
                    .build());
        }
        return results;
    }

    @Override
    @Transactional
    public MemberPermissionSummaryResponse approveStaffMembership(Long orgId, Long membershipId, Long approvedByUserId, List<Long> roleIds, List<Long> groupIds) {
        log.info("Approving staff membership ID: {} in org ID: {} by approver: {}", membershipId, orgId, approvedByUserId);
        Membership member = findMembershipScoped(orgId, membershipId);
        boolean wasActive = MembershipStatus.ACTIVE.equals(member.getStatus());

        member.setStatus(MembershipStatus.ACTIVE);
        member.setApprovedBy(approvedByUserId);
        member.setApprovedAt(java.time.ZonedDateTime.now());
        membershipRepository.save(member);
        if (!wasActive) {
            notifier.accountApproved(member.getOrganizationId(), member.getUserId());
        }

        if (groupIds != null && !groupIds.isEmpty()) {
            assignGroupsToMember(member.getOrganizationId(), membershipId, groupIds);
        }
        if (roleIds != null && !roleIds.isEmpty()) {
            assignRolesToMember(member.getOrganizationId(), membershipId, roleIds);
        }

        return getMemberPermissionSummary(member.getOrganizationId(), membershipId);
    }

    @Override
    @Transactional
    public MemberPermissionSummaryResponse rejectStaffMembership(Long orgId, Long membershipId) {
        log.info("Rejecting staff membership ID: {} in org ID: {}", membershipId, orgId);
        Membership member = findMembershipScoped(orgId, membershipId);

        member.setStatus(MembershipStatus.REJECTED);
        membershipRepository.save(member);

        return getMemberPermissionSummary(member.getOrganizationId(), membershipId);
    }

    @Override
    @Transactional
    public MemberPermissionSummaryResponse provisionStaffUser(Long orgId, CreateStaffUserRequest request) {
        log.info("Provisioning staff user '{}' for organization ID: {} in mode: {}",
                request.getEmail(), orgId, request.getProvisionMode());

        if (orgId == null) {
            throw new BadRequestException("Organization ID must be provided.");
        }

        if (!organizationRepository.existsById(orgId)) {
            throw new ResourceNotFoundException("Organization with ID " + orgId + " not found.");
        }

        String cleanEmail = request.getEmail().trim().toLowerCase();

        // 1. Strictly enforce global and organizational uniqueness: No duplicate email or username allowed
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new DuplicateResourceException("Cannot add user. An account with email '" + cleanEmail + "' already exists in the system.");
        }

        // Determine username: if explicitly provided, enforce uniqueness; if omitted, generate collision-safe username
        String usernameCandidate;
        if (request.getUsername() != null && !request.getUsername().trim().isEmpty()) {
            usernameCandidate = request.getUsername().trim().toLowerCase();
            if (userRepository.existsByUsername(usernameCandidate)) {
                throw new DuplicateResourceException("Cannot add user. An account with username '" + usernameCandidate + "' already exists in the system.");
            }
        } else {
            String base = cleanEmail.split("@")[0].replaceAll("[^a-zA-Z0-9._-]", "");
            if (base.length() < 3) {
                base = "user" + base;
            }
            usernameCandidate = base;
            if (userRepository.existsByUsername(usernameCandidate)) {
                usernameCandidate = base + "_" + orgId + "_" + UUID.randomUUID().toString().substring(0, 4);
            }
        }

        // Determine password
        String encodedPassword;
        boolean isInstant = "INSTANT".equalsIgnoreCase(request.getProvisionMode());
        if (isInstant) {
            if (request.getPassword() == null || request.getPassword().trim().length() < 6) {
                throw new BadRequestException("Password of at least 6 characters is required for instant credential provisioning.");
            }
            encodedPassword = passwordEncoder.encode(request.getPassword().trim());
        } else {
            // Email invite mode: temporary randomized password
            encodedPassword = passwordEncoder.encode(UUID.randomUUID().toString());
        }

        com.student.management.iam.user.entity.User newUser = com.student.management.iam.user.entity.User.builder()
                .username(usernameCandidate)
                .email(cleanEmail)
                .password(encodedPassword)
                .fullName(request.getFullName().trim())
                .role("STAFF")
                .isSuperAdmin(false)
                .build();

        com.student.management.iam.user.entity.User user = userRepository.save(newUser);
        log.info("Created new user account ID {} with username '{}'", user.getId(), user.getUsername());

        // 2. Create Membership in target organization
        Membership membership = Membership.builder()
                .userId(user.getId())
                .organizationId(orgId)
                .status(MembershipStatus.ACTIVE)
                .build();
        Membership savedMembership = membershipRepository.save(membership);
        organizationRepository.findById(orgId).ifPresent(org ->
                notifier.staffWelcome(orgId, user.getId(), org.getName()));

        // 3. Assign Direct Roles
        if (request.getRoleIds() != null && !request.getRoleIds().isEmpty()) {
            assignRolesToMember(orgId, savedMembership.getId(), request.getRoleIds());
        }

        // 4. Assign Groups
        if (request.getGroupIds() != null && !request.getGroupIds().isEmpty()) {
            assignGroupsToMember(orgId, savedMembership.getId(), request.getGroupIds());
        }

        // 5. If Email Invite mode, dispatch OTP email onboarding handshake
        if ("EMAIL_INVITE".equalsIgnoreCase(request.getProvisionMode())) {
            try {
                otpService.generateAndSendOtp(cleanEmail, "STAFF_INVITE");
                log.info("Staff invitation OTP successfully dispatched to {}", cleanEmail);
            } catch (Exception ex) {
                log.error("Failed to send onboarding email to {}: {}", cleanEmail, ex.getMessage());
                // Non-fatal to transaction so membership is created, but log error
            }
        }

        return getMemberPermissionSummary(savedMembership.getId());
    }

    @Override
    @Transactional
    public MemberPermissionSummaryResponse updateMembershipStatus(Long orgId, Long membershipId, UpdateMembershipStatusRequest request) {
        log.info("Updating membership ID {} in organization ID {} to status: {}",
                membershipId, orgId, request.getStatus());

        if (orgId == null) {
            throw new BadRequestException("Organization ID must be provided.");
        }

        // Enforce anti-enumeration: return 404 if not found within this organization
        Membership membership = membershipRepository.findByIdAndOrganizationId(membershipId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff membership ID " + membershipId + " not found in organization ID " + orgId));

        if (request.getStatus() != null) {
            MembershipStatus previous = membership.getStatus();
            membership.setStatus(request.getStatus());
            membershipRepository.save(membership);
            evictOrgPermissionCache(orgId);
            if (MembershipStatus.ACTIVE.equals(request.getStatus()) && !MembershipStatus.ACTIVE.equals(previous)) {
                if (MembershipStatus.SUSPENDED.equals(previous)) {
                    notifier.accountReactivated(orgId, membership.getUserId());
                } else {
                    notifier.accountApproved(orgId, membership.getUserId());
                }
            }
        }

        return getMemberPermissionSummary(membership.getId());
    }
}
