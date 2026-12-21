package com.student.management.config;

import com.student.management.iam.user.repository.UserRepository;
import com.student.management.platform.repository.OrganizationRepository;
import com.student.management.platform.repository.SubscriptionPlanRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("h2")
class DataInitializerTest {

    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private SubscriptionPlanRepository subscriptionPlanRepository;

    @Test
    @DisplayName("Startup seed creates the platform super admin, plans, and no school or school-level user")
    void seedCreatesOnlyPlatformLevelData() {
        var superAdmin = userRepository.findByUsername("superadmin").orElseThrow();
        assertEquals("PLATFORM_SUPER_ADMIN", superAdmin.getRole());
        assertTrue(Boolean.TRUE.equals(superAdmin.getIsSuperAdmin()));

        assertFalse(userRepository.existsByUsername("admin"), "no default school-level admin account");
        assertFalse(organizationRepository.existsBySlug("delhi-public-school"), "no sample school is seeded");
        assertTrue(subscriptionPlanRepository.findByName("STANDARD").isPresent());
    }

    @Test
    @DisplayName("Sample data is allowed on in-memory and local databases")
    void allowsLocalDatabases() {
        assertTrue(DataInitializer.isLocalDatabase("jdbc:h2:mem:student_db;DB_CLOSE_DELAY=-1"));
        assertTrue(DataInitializer.isLocalDatabase("jdbc:postgresql://localhost:5432/student_db"));
        assertTrue(DataInitializer.isLocalDatabase("jdbc:postgresql://127.0.0.1:5432/student_db"));
        assertTrue(DataInitializer.isLocalDatabase("JDBC:POSTGRESQL://LOCALHOST/student_db"));
    }

    @Test
    @DisplayName("Sample data is refused on remote or unknown databases")
    void refusesRemoteOrUnknownDatabases() {
        assertFalse(DataInitializer.isLocalDatabase("jdbc:postgresql://dpg-abc123.oregon-postgres.render.com:5432/db"));
        assertFalse(DataInitializer.isLocalDatabase("jdbc:postgresql://db.prod.example.com/student_db?host=localhost.example.com"));
        assertFalse(DataInitializer.isLocalDatabase(""));
        assertFalse(DataInitializer.isLocalDatabase(null));
    }
}
