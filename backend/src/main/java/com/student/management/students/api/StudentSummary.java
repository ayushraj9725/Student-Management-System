package com.student.management.students.api;

import lombok.Builder;

/** The small, safe slice of a student that other modules may read. */
@Builder
public record StudentSummary(
        Long id,
        String studentCode,
        String fullName,
        String status,
        Long standardId,
        boolean medicalAlert
) {
}
