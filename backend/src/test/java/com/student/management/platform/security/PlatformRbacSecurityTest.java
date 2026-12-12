package com.student.management.platform.security;

import com.student.management.iam.user.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class PlatformRbacSecurityTest {

    @Test
    @DisplayName("PLATFORM_SUPER_ADMIN role generates ROLE_PLATFORM_SUPER_ADMIN authority")
    void platformSuperAdmin_authorities() {
        User superAdmin = User.builder()
                .username("superadmin")
                .role("PLATFORM_SUPER_ADMIN")
                .isSuperAdmin(true)
                .build();

        Collection<? extends GrantedAuthority> authorities = superAdmin.getAuthorities();
        Set<String> authStrings = authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());

        assertTrue(authStrings.contains("ROLE_PLATFORM_SUPER_ADMIN"));
    }

    @Test
    @DisplayName("ONBOARDING_SPECIALIST role generates ROLE_ONBOARDING_SPECIALIST authority")
    void onboardingSpecialist_authorities() {
        User user = User.builder()
                .username("riya")
                .role("ONBOARDING_SPECIALIST")
                .isSuperAdmin(false)
                .build();

        Collection<? extends GrantedAuthority> authorities = user.getAuthorities();
        Set<String> authStrings = authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());

        assertTrue(authStrings.contains("ROLE_ONBOARDING_SPECIALIST"));
        assertFalse(authStrings.contains("ROLE_PLATFORM_SUPER_ADMIN"));
    }

    @Test
    @DisplayName("SUPPORT_ENGINEER role generates ROLE_SUPPORT_ENGINEER authority")
    void supportEngineer_authorities() {
        User user = User.builder()
                .username("arjun")
                .role("SUPPORT_ENGINEER")
                .isSuperAdmin(false)
                .build();

        Collection<? extends GrantedAuthority> authorities = user.getAuthorities();
        Set<String> authStrings = authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());

        assertTrue(authStrings.contains("ROLE_SUPPORT_ENGINEER"));
        assertFalse(authStrings.contains("ROLE_PLATFORM_SUPER_ADMIN"));
        assertFalse(authStrings.contains("ROLE_ONBOARDING_SPECIALIST"));
    }

    @Test
    @DisplayName("BILLING_OPERATIONS role generates ROLE_BILLING_OPERATIONS authority")
    void billingOperations_authorities() {
        User user = User.builder()
                .username("priya")
                .role("BILLING_OPERATIONS")
                .isSuperAdmin(false)
                .build();

        Collection<? extends GrantedAuthority> authorities = user.getAuthorities();
        Set<String> authStrings = authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());

        assertTrue(authStrings.contains("ROLE_BILLING_OPERATIONS"));
        assertFalse(authStrings.contains("ROLE_PLATFORM_SUPER_ADMIN"));
        assertFalse(authStrings.contains("ROLE_ONBOARDING_SPECIALIST"));
    }
}
