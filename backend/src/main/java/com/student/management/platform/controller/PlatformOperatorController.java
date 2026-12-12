package com.student.management.platform.controller;

import com.student.management.platform.dto.request.AcceptOperatorInviteRequest;
import com.student.management.platform.dto.request.InviteOperatorRequest;
import com.student.management.platform.dto.response.OperatorResponse;
import com.student.management.platform.service.PlatformOperatorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("${api.prefix:/api/v1}/platform/operators")
@RequiredArgsConstructor
public class PlatformOperatorController {

    private final PlatformOperatorService operatorService;

    @GetMapping
    @PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS')")
    public ResponseEntity<List<OperatorResponse>> getAllOperators() {
        log.debug("REST request to list all platform operators");
        return ResponseEntity.ok(operatorService.getAllOperators());
    }

    @PostMapping("/invite")
    @PreAuthorize("hasRole('PLATFORM_SUPER_ADMIN')")
    public ResponseEntity<OperatorResponse> inviteOperator(
            @Valid @RequestBody InviteOperatorRequest request,
            Authentication authentication) {
        String inviter = authentication != null ? authentication.getName() : "PLATFORM_SUPER_ADMIN";
        log.info("REST request to invite operator '{}' by '{}'", request.getEmail(), inviter);
        OperatorResponse response = operatorService.inviteOperator(request, inviter);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @DeleteMapping("/invitations/{id}")
    @PreAuthorize("hasRole('PLATFORM_SUPER_ADMIN')")
    public ResponseEntity<Map<String, String>> revokeInvitation(@PathVariable Long id) {
        log.info("REST request to revoke invitation #{}", id);
        operatorService.revokeInvitation(id);
        return ResponseEntity.ok(Map.of("message", "Invitation successfully revoked"));
    }

    @DeleteMapping("/{userId}")
    @PreAuthorize("hasRole('PLATFORM_SUPER_ADMIN')")
    public ResponseEntity<Map<String, String>> removeOperator(
            @PathVariable Long userId,
            Authentication authentication) {
        String caller = authentication != null ? authentication.getName() : null;
        log.info("REST request to delete operator user ID: {} by '{}'", userId, caller);
        operatorService.removeOperator(userId, caller);
        return ResponseEntity.ok(Map.of("message", "Operator account successfully removed"));
    }

    @PostMapping("/accept-invite")
    public ResponseEntity<Map<String, String>> acceptInvitation(@Valid @RequestBody AcceptOperatorInviteRequest request) {
        log.info("REST request to accept operator invitation");
        operatorService.acceptInvitation(request);
        return ResponseEntity.ok(Map.of("message", "Invitation accepted successfully. You can now log in to the Platform Control Plane."));
    }
}
