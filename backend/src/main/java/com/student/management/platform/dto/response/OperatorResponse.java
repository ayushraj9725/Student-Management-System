package com.student.management.platform.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperatorResponse {

    private Long id;
    private String fullName;
    private String email;
    private String role;
    private String status;
    private String lastActive;
    private Instant createdAt;
    private String createdBy;
    private boolean isPendingInvite;
    private String activationLink;
}
