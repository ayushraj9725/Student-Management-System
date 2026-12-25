package com.student.management.students.dto;

import com.student.management.students.entity.Student;

import java.time.LocalDate;

/** The student row: used for list items, the profile header and the result of add. */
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
) {
    public static StudentResponse of(Student s, String standardName) {
        return new StudentResponse(s.getId(), s.getStudentCode(), s.getAdmissionNumber(), s.getStatus().name(),
                s.getStandardId(), standardName, s.getFirstName(), s.getMiddleName(), s.getLastName(),
                s.isSingleName(), s.getFullName(), s.getDateOfBirth(), s.getGender(), s.getCompletionPercent(),
                s.isReadyForRegistration(), s.isMedicalAlert(), s.getExitDate(), s.getVersion());
    }
}
