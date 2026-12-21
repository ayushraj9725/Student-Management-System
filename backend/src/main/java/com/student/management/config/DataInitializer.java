package com.student.management.config;

import com.student.management.iam.user.entity.User;
import com.student.management.iam.user.repository.UserRepository;
import com.student.management.iam.entity.Permission;
import com.student.management.iam.entity.Role;
import com.student.management.iam.entity.RolePermission;
import com.student.management.iam.repository.PermissionRepository;
import com.student.management.iam.repository.RolePermissionRepository;
import com.student.management.iam.repository.RoleRepository;
import com.student.management.platform.entity.SubscriptionPlan;
import com.student.management.platform.repository.SubscriptionPlanRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.*;

/**
 * Local-development bootstrap: subscription plans, the permission catalog, template roles, and the
 * platform super admin. It never creates a school or any school-level user; schools are onboarded
 * through the platform console.
 */
@Slf4j
@Configuration
@Profile({"dev", "h2", "local"})
public class DataInitializer {

    /**
     * The sample data creates well-known credentials, so it is only ever allowed on a local or
     * in-memory database. A server that runs this profile by mistake against a remote database
     * is left untouched.
     */
    static boolean isLocalDatabase(String jdbcUrl) {
        if (jdbcUrl == null || jdbcUrl.isBlank()) {
            return false;
        }
        String url = jdbcUrl.toLowerCase(Locale.ROOT);
        return url.startsWith("jdbc:h2:")
                || url.contains("//localhost")
                || url.contains("//127.0.0.1")
                || url.contains("//[::1]");
    }

    @Bean
    CommandLineRunner initDatabase(
            @Value("${spring.datasource.url:}") String datasourceUrl,
            UserRepository userRepository,
            SubscriptionPlanRepository subscriptionPlanRepository,
            PermissionRepository permissionRepository,
            RoleRepository roleRepository,
            RolePermissionRepository rolePermissionRepository,
            PasswordEncoder passwordEncoder
    ) {
        return args -> {
            if (!isLocalDatabase(datasourceUrl)) {
                log.warn("Sample data seeding skipped: the datasource is not a local or in-memory database.");
                return;
            }

            // 1. Seed Subscription Plans (FREE, STANDARD, ENTERPRISE) so schools can be onboarded
            if (subscriptionPlanRepository.count() == 0) {
                subscriptionPlanRepository.save(new SubscriptionPlan(
                        "FREE", 100, 10, 0,
                        "[\"STUDENT_CRUD\", \"COURSE_VIEW\"]"
                ));
                subscriptionPlanRepository.save(new SubscriptionPlan(
                        "STANDARD", 1000, 50, 4900,
                        "[\"STUDENT_CRUD\", \"COURSE_VIEW\", \"ATTENDANCE_MODULE\", \"EXPORT_REPORTS\"]"
                ));
                subscriptionPlanRepository.save(new SubscriptionPlan(
                        "ENTERPRISE", 100000, 500, 19900,
                        "[\"ALL_MODULES\", \"ADVANCED_ANALYTICS\", \"CUSTOM_ROLES\", \"PRIORITY_SUPPORT\"]"
                ));
                log.info("Seeded 3 subscription plans: FREE, STANDARD, ENTERPRISE");
            }

            // 3. Seed / Sync System Permission Capabilities Catalog idempotently
            Map<String, Permission> permMap = new HashMap<>();
            for (Permission existing : permissionRepository.findAll()) {
                permMap.put(existing.getCode(), existing);
            }
            int addedPerms = 0;
            for (com.student.management.iam.catalog.PermissionCatalog.PermissionDefinition def :
                    com.student.management.iam.catalog.PermissionCatalog.allDefinitions()) {
                if (!permMap.containsKey(def.code())) {
                    Permission saved = permissionRepository.save(new Permission(def.code(), def.description()));
                    permMap.put(saved.getCode(), saved);
                    addedPerms++;
                }
            }
            if (addedPerms > 0) {
                log.info("Synced {} capability permissions from PermissionCatalog (total: {})", addedPerms, permMap.size());
            }

            // 4. Seed Standard Template Roles (SCHOOL_ADMIN, TEACHER, REGISTRAR)
            if (roleRepository.count() == 0) {
                Role adminRole = roleRepository.save(new Role(null, "SCHOOL_ADMIN", "Full administrative control within the school"));
                Role teacherRole = roleRepository.save(new Role(null, "TEACHER", "Instructional faculty with grading and attendance privileges"));
                Role registrarRole = roleRepository.save(new Role(null, "REGISTRAR", "Academic records manager for enrollments and transcripts"));

                for (Permission p : permMap.values()) {
                    rolePermissionRepository.save(new RolePermission(adminRole.getId(), p.getId()));
                }

                for (String code : Arrays.asList("student:read", "course:read", "attendance:mark", "grade:enter")) {
                    Permission p = permMap.get(code);
                    if (p != null) {
                        rolePermissionRepository.save(new RolePermission(teacherRole.getId(), p.getId()));
                    }
                }

                for (String code : Arrays.asList("student:read", "student:create", "student:update", "course:read", "report:export")) {
                    Permission p = permMap.get(code);
                    if (p != null) {
                        rolePermissionRepository.save(new RolePermission(registrarRole.getId(), p.getId()));
                    }
                }
                log.info("Seeded 3 template roles: SCHOOL_ADMIN, TEACHER, REGISTRAR with capabilities");
            }

            // 4b. Idempotently sync new PermissionCatalog capabilities into template SCHOOL_ADMIN role
            roleRepository.findByNameAndOrganizationIdIsNull("SCHOOL_ADMIN").ifPresent(adminRole -> {
                java.util.Set<Long> existingPermIds = rolePermissionRepository.findAllByRoleId(adminRole.getId())
                        .stream()
                        .map(RolePermission::getPermissionId)
                        .collect(java.util.stream.Collectors.toSet());
                int syncedAdminPerms = 0;
                for (Permission p : permMap.values()) {
                    if (!existingPermIds.contains(p.getId())) {
                        rolePermissionRepository.save(new RolePermission(adminRole.getId(), p.getId()));
                        syncedAdminPerms++;
                    }
                }
                if (syncedAdminPerms > 0) {
                    log.info("Synced {} new capability permissions to template SCHOOL_ADMIN role (total: {})",
                            syncedAdminPerms, existingPermIds.size() + syncedAdminPerms);
                }
            });

            // 5. Seed the platform super admin, the only account created at platform level.
            // School heads and every other school user are created through tenant onboarding.
            User platformSuperAdmin = userRepository.findByUsername("superadmin").orElse(null);
            if (platformSuperAdmin == null) {
                userRepository.save(new User(
                        "superadmin",
                        "superadmin@myeducare.internal",
                        passwordEncoder.encode("SuperAdmin@2026"),
                        "Platform Operator",
                        "PLATFORM_SUPER_ADMIN",
                        true
                ));
                log.info("Seeded platform super admin: superadmin");
            } else if (platformSuperAdmin.getPassword() == null || !platformSuperAdmin.getPassword().startsWith("$2")) {
                platformSuperAdmin.setPassword(passwordEncoder.encode("SuperAdmin@2026"));
                userRepository.save(platformSuperAdmin);
                log.info("Synchronized platform super admin password with BCrypt encoding");
            }
        };
    }
}
