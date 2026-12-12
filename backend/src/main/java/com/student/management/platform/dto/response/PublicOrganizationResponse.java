package com.student.management.platform.dto.response;

import com.student.management.platform.enums.OrganizationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

/**
 * Minimal tenant-safe DTO for public/unauthenticated slug resolution.
 * Strips internal fields such as contactEmail, activationOtp, createdBy, and updatedBy.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicOrganizationResponse {
    private Long id;
    private String name;
    private String slug;
    private String planName;
    private OrganizationStatus status;
    private Set<String> enabledApplications;
}
