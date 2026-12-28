package com.student.management.config;

import com.student.management.iam.catalog.PermissionCatalog;
import com.student.management.iam.entity.Permission;
import com.student.management.iam.entity.Role;
import com.student.management.iam.entity.RolePermission;
import com.student.management.iam.repository.PermissionRepository;
import com.student.management.iam.repository.RolePermissionRepository;
import com.student.management.iam.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Profile-agnostic idempotent startup synchronizer (runs in dev, h2, testing, and prod).
 * Ensures all PermissionCatalog capabilities exist in DB and that the global template
 * SCHOOL_ADMIN role (organizationId IS NULL) always holds every system permission so
 * tenant owners can access and delegate all applications enabled for their school.
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class CatalogAndTemplateRoleSync implements ApplicationRunner {

    private final PermissionRepository permissionRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // 1. Idempotently sync PermissionCatalog into permissions table
        Map<String, Permission> permMap = new HashMap<>();
        for (Permission existing : permissionRepository.findAll()) {
            permMap.put(existing.getCode(), existing);
        }

        int addedPerms = 0;
        for (PermissionCatalog.PermissionDefinition def : PermissionCatalog.allDefinitions()) {
            if (!permMap.containsKey(def.code())) {
                Permission saved = permissionRepository.save(new Permission(def.code(), def.description()));
                permMap.put(saved.getCode(), saved);
                addedPerms++;
            }
        }
        if (addedPerms > 0) {
            log.info("[CatalogSync] Added {} new capability permissions (total: {})", addedPerms, permMap.size());
        }

        // 2. Ensure global template SCHOOL_ADMIN role exists and holds all catalog permissions
        Role adminRole = roleRepository.findByNameAndOrganizationIdIsNull("SCHOOL_ADMIN")
                .orElseGet(() -> {
                    Role created = roleRepository.save(
                            new Role(null, "SCHOOL_ADMIN", "Full administrative control within the school")
                    );
                    log.info("[CatalogSync] Created missing template SCHOOL_ADMIN role (id={})", created.getId());
                    return created;
                });

        Set<Long> existingPermIds = rolePermissionRepository.findAllByRoleId(adminRole.getId())
                .stream()
                .map(RolePermission::getPermissionId)
                .collect(Collectors.toSet());

        int syncedAdminPerms = 0;
        for (Permission p : permMap.values()) {
            if (!existingPermIds.contains(p.getId())) {
                rolePermissionRepository.save(new RolePermission(adminRole.getId(), p.getId()));
                syncedAdminPerms++;
            }
        }
        if (syncedAdminPerms > 0) {
            log.info("[CatalogSync] Synced {} missing capability permissions to template SCHOOL_ADMIN role (total: {})",
                    syncedAdminPerms, existingPermIds.size() + syncedAdminPerms);
        }

        createTemplate(permMap, "REGISTRAR", "Academic records manager for enrollments and transcripts",
                "student:read", "student:create", "student:update", "student:export", "course:read", "report:export");
        createTemplate(permMap, "MEDICAL_STAFF", "Student health records and counselling notes",
                "student:read", "student:health:read", "student:health:update", "student:health:counselling");
        createTemplate(permMap, "TEACHER", "Instructional faculty with grading and attendance privileges",
                "course:read", "attendance:mark", "grade:enter");
    }

    private void createTemplate(Map<String, Permission> permissions, String name, String description, String... codes) {
        if (roleRepository.existsByNameAndOrganizationIdIsNull(name)) return;
        Role role = roleRepository.save(new Role(null, name, description));
        for (String code : codes) {
            rolePermissionRepository.save(new RolePermission(role.getId(), permissions.get(code).getId()));
        }
    }
}
