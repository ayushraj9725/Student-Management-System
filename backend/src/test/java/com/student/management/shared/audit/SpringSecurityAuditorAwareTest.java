package com.student.management.shared.audit;

import com.student.management.iam.user.entity.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SpringSecurityAuditorAwareTest {

    private SpringSecurityAuditorAware auditorAware;

    @BeforeEach
    void setUp() {
        auditorAware = new SpringSecurityAuditorAware();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Should return empty when no security context exists")
    void getCurrentAuditor_unauthenticated_returnsEmpty() {
        Optional<Long> auditor = auditorAware.getCurrentAuditor();
        assertTrue(auditor.isEmpty());
    }

    @Test
    @DisplayName("Should return empty for anonymous user authentication")
    void getCurrentAuditor_anonymousUser_returnsEmpty() {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "anonymousUser", null, Collections.emptyList()
        );
        SecurityContextHolder.getContext().setAuthentication(auth);

        Optional<Long> auditor = auditorAware.getCurrentAuditor();
        assertTrue(auditor.isEmpty());
    }

    @Test
    @DisplayName("Should resolve exact numeric User ID for authenticated user principal")
    void getCurrentAuditor_authenticatedUser_returnsUserId() {
        User user = User.builder()
                .id(42L)
                .username("superadmin")
                .email("superadmin@myschoolcare.in")
                .role("PLATFORM_SUPER_ADMIN")
                .build();

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                user, null, user.getAuthorities()
        );
        SecurityContextHolder.getContext().setAuthentication(auth);

        Optional<Long> auditor = auditorAware.getCurrentAuditor();
        assertTrue(auditor.isPresent());
        assertEquals(42L, auditor.get());
    }
}
