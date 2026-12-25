package com.student.management.students.dto;

import java.time.LocalDate;

/** A student who looks like the one being added. */
public record DuplicateMatch(
        Long id,
        String studentCode,
        String fullName,
        LocalDate dateOfBirth,
        Long standardId,
        String standardName
) {
}
