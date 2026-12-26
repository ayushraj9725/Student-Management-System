package com.student.management.students.api;

import lombok.Builder;

import java.util.List;
import java.util.Optional;

/**
 * Read-only entry point other modules (Admission, Academic, Attendance, Fee, Communication) use to read
 * student data. They never touch the directory tables. Always tenant scoped. Returns small read objects only,
 * never entities, health details or sensitive values.
 */
public interface StudentDirectoryApi {

    Optional<StudentSummary> findSummary(Long organizationId, Long studentId);

    @Builder
    record RegistrationState(int completionPercent, boolean readyForRegistration, List<String> missingItems) {}

    Optional<RegistrationState> findRegistrationState(Long organizationId, Long studentId);

    List<StudentSummary> findSiblings(Long organizationId, Long studentId, int page, int size);
}
