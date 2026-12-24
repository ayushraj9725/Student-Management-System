package com.student.management.students.api;

/** The small, safe slice of a student that other modules may read. */
public record StudentSummary(
        Long id,
        String studentCode,
        String fullName,
        String status,
        Long standardId,
        boolean medicalAlert
) {
}
