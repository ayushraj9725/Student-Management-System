package com.student.management.students.dto.response;

import lombok.Builder;

import java.time.LocalDate;

/** The student row: used for list items, the profile header and the result of add. */
@Builder
public record StudentResponse(
        Long id,
        String studentCode,
        String admissionNumber,
        String status,
        Long standardId,
        String standardName,
        String firstName,
        String middleName,
        String lastName,
        boolean singleName,
        String fullName,
        LocalDate dateOfBirth,
        String gender,
        int completionPercent,
        boolean readyForRegistration,
        boolean medicalAlert,
        LocalDate exitDate,
        Long version
) {}
