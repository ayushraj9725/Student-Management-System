package com.student.management.config;

import com.student.management.iam.user.entity.User;
import com.student.management.iam.user.repository.UserRepository;
import com.student.management.platform.entity.SubscriptionPlan;
import com.student.management.platform.repository.SubscriptionPlanRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

/**
 * Local-development bootstrap: subscription plans and the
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

            // 2. Seed the platform super admin, the only account created at platform level.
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
