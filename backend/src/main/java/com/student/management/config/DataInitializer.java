package com.student.management.config;

import com.student.management.iam.user.entity.User;
import com.student.management.iam.user.repository.UserRepository;
import com.student.management.iam.entity.Membership;
import com.student.management.iam.entity.Permission;
import com.student.management.iam.entity.Role;
import com.student.management.iam.entity.RolePermission;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.repository.MembershipRepository;
import com.student.management.iam.repository.PermissionRepository;
import com.student.management.iam.repository.RolePermissionRepository;
import com.student.management.iam.repository.RoleRepository;
import com.student.management.platform.entity.Organization;
import com.student.management.platform.entity.SubscriptionPlan;
import com.student.management.platform.enums.OrganizationStatus;
import com.student.management.platform.repository.OrganizationRepository;
import com.student.management.platform.repository.SubscriptionPlanRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.*;

/**
 * Data initializer bootstrapping seed data for plans, permissions, template roles, and default tenant.
 */
@Slf4j
@Configuration
@Profile({"dev", "h2", "local"})
public class DataInitializer {

    @Bean
    CommandLineRunner initDatabase(
            UserRepository userRepository,
            SubscriptionPlanRepository subscriptionPlanRepository,
            OrganizationRepository organizationRepository,
            PermissionRepository permissionRepository,
            RoleRepository roleRepository,
            RolePermissionRepository rolePermissionRepository,
            MembershipRepository membershipRepository,
            PasswordEncoder passwordEncoder
    ) {
        return args -> {
            // 1. Seed Subscription Plans (FREE, STANDARD, ENTERPRISE)
            SubscriptionPlan standardPlan = null;
            if (subscriptionPlanRepository.count() == 0) {
                subscriptionPlanRepository.save(new SubscriptionPlan(
                        "FREE", 100, 10, 0,
                        "[\"STUDENT_CRUD\", \"COURSE_VIEW\"]"
                ));
                standardPlan = subscriptionPlanRepository.save(new SubscriptionPlan(
                        "STANDARD", 1000, 50, 4900,
                        "[\"STUDENT_CRUD\", \"COURSE_VIEW\", \"ATTENDANCE_MODULE\", \"EXPORT_REPORTS\"]"
                ));
                subscriptionPlanRepository.save(new SubscriptionPlan(
                        "ENTERPRISE", 100000, 500, 19900,
                        "[\"ALL_MODULES\", \"ADVANCED_ANALYTICS\", \"CUSTOM_ROLES\", \"PRIORITY_SUPPORT\"]"
                ));
                log.info("Seeded 3 subscription plans: FREE, STANDARD, ENTERPRISE");
            } else {
                standardPlan = subscriptionPlanRepository.findByName("STANDARD").orElse(null);
            }

            // 2. Seed Default Organization / School (Delhi Public School)
            Organization defaultOrg = null;
            if (organizationRepository.count() == 0 && standardPlan != null) {
                defaultOrg = organizationRepository.save(new Organization(
                        "Delhi Public School",
                        "delhi-public-school",
                        standardPlan.getId(),
                        OrganizationStatus.ACTIVE,
                        "principal@dps.edu"
                ));
                log.info("Seeded default organization: Delhi Public School (delhi-public-school)");
            } else {
                defaultOrg = organizationRepository.findBySlug("delhi-public-school").orElse(null);
            }
            // Local-only sample school: entitle it explicitly (organizations have no implicit default applications)
            if (defaultOrg != null && defaultOrg.getEnabledApplicationCodes().isEmpty()) {
                defaultOrg.setEnabledApplications(new HashSet<>(Arrays.asList(
                        "IAM_GOVERNANCE", "STUDENT_MANAGEMENT", "STAFF_MANAGEMENT", "ATTENDANCE", "COMMUNICATION")));
                defaultOrg = organizationRepository.save(defaultOrg);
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

            // 5. Seed Default Admin User & Platform Super Admin
            User defaultAdmin = null;
            if (userRepository.count() == 0) {
                defaultAdmin = new User(
                        "admin",
                        "admin@myeducare.internal",
                        passwordEncoder.encode("admin123"),
                        "System Administrator",
                        "ADMIN",
                        false
                );
                userRepository.save(defaultAdmin);
                log.info("Seeded default user: admin");

                User platformSuperAdmin = new User(
                        "superadmin",
                        "superadmin@myeducare.internal",
                        passwordEncoder.encode("SuperAdmin@2026"),
                        "Platform Operator",
                        "PLATFORM_SUPER_ADMIN",
                        true
                );
                userRepository.save(platformSuperAdmin);
                log.info("Seeded platform super admin: superadmin");
            } else {
                defaultAdmin = userRepository.findByUsername("admin").orElse(null);
                if (defaultAdmin != null) {
                    if (defaultAdmin.getPassword() == null || !defaultAdmin.getPassword().startsWith("$2")) {
                        defaultAdmin.setPassword(passwordEncoder.encode("admin123"));
                    }
                    if (defaultAdmin.getEmail() == null) {
                        defaultAdmin.setEmail("admin@myeducare.internal");
                    }
                    userRepository.save(defaultAdmin);
                    log.info("Synchronized admin user credentials with BCrypt encoding");
                }

                User platformSuperAdmin = userRepository.findByUsername("superadmin").orElse(null);
                if (platformSuperAdmin == null) {
                    platformSuperAdmin = new User(
                            "superadmin",
                            "superadmin@myeducare.internal",
                            passwordEncoder.encode("SuperAdmin@2026"),
                            "Platform Operator",
                            "PLATFORM_SUPER_ADMIN",
                            true
                    );
                    userRepository.save(platformSuperAdmin);
                    log.info("Seeded platform super admin: superadmin");
                } else if (platformSuperAdmin.getPassword() == null || !platformSuperAdmin.getPassword().startsWith("$2")) {
                    platformSuperAdmin.setPassword(passwordEncoder.encode("SuperAdmin@2026"));
                    userRepository.save(platformSuperAdmin);
                    log.info("Synchronized platform super admin password with BCrypt encoding");
                }
            }

            // 6. Link defaultAdmin to Default Organization via Membership
            if (defaultAdmin != null && defaultOrg != null) {
                if (!membershipRepository.existsByUserIdAndOrganizationId(defaultAdmin.getId(), defaultOrg.getId())) {
                    membershipRepository.save(new Membership(
                            defaultAdmin.getId(),
                            defaultOrg.getId(),
                            MembershipStatus.ACTIVE
                    ));
                    log.info("Linked user 'admin' to 'Delhi Public School' as ACTIVE member");
                }
            }
        };
    }
}
