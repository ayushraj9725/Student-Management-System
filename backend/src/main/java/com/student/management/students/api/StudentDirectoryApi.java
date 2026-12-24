package com.student.management.students.api;

import java.util.Optional;

/**
 * Read-only entry point other modules (Admission, Academic, Attendance, Fee, Communication) use to read
 * student data. They never touch the directory tables. Always tenant scoped. Returns small read objects only,
 * never entities, health details or sensitive values. Implemented in a later step.
 */
public interface StudentDirectoryApi {

    Optional<StudentSummary> findSummary(Long organizationId, Long studentId);
}
