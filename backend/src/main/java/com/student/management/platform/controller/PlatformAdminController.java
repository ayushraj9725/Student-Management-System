package com.student.management.platform.controller;

import com.student.management.platform.dto.request.CreateOrganizationRequest;
import com.student.management.platform.dto.request.UpdateOrganizationStatusRequest;
import com.student.management.platform.dto.response.OrganizationResponse;
import com.student.management.platform.dto.response.PublicOrganizationResponse;
import com.student.management.platform.dto.response.SubscriptionPlanResponse;
import com.student.management.platform.dto.response.TenantAnalyticsResponse;
import com.student.management.platform.service.PlatformService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller exposing endpoints exclusively for Platform Super Admins to govern client tenants.
 */
@Slf4j
@RestController
@RequestMapping("${api.prefix:/api/v1}/platform")
@RequiredArgsConstructor
public class PlatformAdminController {

    private final PlatformService platformService;

    @GetMapping("/plans")
    @PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS')")
    public ResponseEntity<List<SubscriptionPlanResponse>> getAllPlans() {
        log.debug("REST request to get all subscription plans");
        return ResponseEntity.ok(platformService.getAllPlans());
    }

    @GetMapping("/organizations")
    @PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS')")
    public ResponseEntity<List<OrganizationResponse>> getAllOrganizations() {
        log.debug("REST request to get all organizations");
        return ResponseEntity.ok(platformService.getAllOrganizations());
    }

    @GetMapping("/organizations/slug/{slug}")
    public ResponseEntity<PublicOrganizationResponse> getOrganizationBySlug(@PathVariable String slug) {
        log.debug("REST request to get organization by slug: {}", slug);
        OrganizationResponse org = platformService.getOrganizationBySlug(slug);
        return ResponseEntity.ok(PublicOrganizationResponse.builder()
                .id(org.getId())
                .name(org.getName())
                .slug(org.getSlug())
                .planName(org.getPlanName())
                .status(org.getStatus())
                .enabledApplications(org.getEnabledApplications())
                .build());
    }

    @PostMapping("/organizations")
    @PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST')")
    public ResponseEntity<OrganizationResponse> createOrganization(@Valid @RequestBody CreateOrganizationRequest request) {
        log.info("REST request to onboard organization: {}", request.getName());
        OrganizationResponse response = platformService.createOrganization(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PatchMapping("/organizations/{id}/status")
    @PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST')")
    public ResponseEntity<OrganizationResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateOrganizationStatusRequest request) {
        log.info("REST request to update status for organization ID: {}", id);
        return ResponseEntity.ok(platformService.updateOrganizationStatus(id, request));
    }

    @PostMapping("/organizations/{id}/resend-invite")
    @PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST')")
    public ResponseEntity<OrganizationResponse> resendOnboardingInvite(@PathVariable Long id) {
        log.info("REST request to resend onboarding invite for organization ID: {}", id);
        return ResponseEntity.ok(platformService.resendOnboardingInvite(id));
    }

    @GetMapping("/organizations/{id}/analytics")
    @PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS')")
    public ResponseEntity<TenantAnalyticsResponse> getTenantAnalytics(@PathVariable Long id) {
        log.debug("REST request to get analytics for organization ID: {}", id);
        return ResponseEntity.ok(platformService.getTenantAnalytics(id));
    }

    @PutMapping("/organizations/{id}/applications")
    @PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST')")
    public ResponseEntity<OrganizationResponse> updateOrganizationApplications(
            @PathVariable Long id,
            @Valid @RequestBody com.student.management.platform.dto.request.UpdateOrganizationApplicationsRequest request) {
        log.info("REST request to update applications for organization ID: {}", id);
        return ResponseEntity.ok(platformService.updateOrganizationApplications(id, request));
    }

    @GetMapping("/applications/catalog")
    @PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS')")
    public ResponseEntity<List<com.student.management.platform.dto.response.ApplicationModuleCatalogDto>> getApplicationCatalog() {
        log.debug("REST request to get platform application catalog");
        return ResponseEntity.ok(platformService.getApplicationCatalog());
    }
}
