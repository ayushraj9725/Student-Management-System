package com.student.management.students.dto.request;

import com.student.management.students.enums.Gender;
import com.student.management.students.enums.ParentRelationship;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.time.LocalDate;

/** Minimum fields to register a student. Everything else is filled later, section by section. singleName empty means false. */
@Builder
public record CreateStudentRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = Names.PATTERN, message = Names.MESSAGE) String firstName,
        @Size(max = 100) @Pattern(regexp = "^$|" + Names.PATTERN, message = Names.MESSAGE) String middleName,
        @Size(max = 100) @Pattern(regexp = "^$|" + Names.PATTERN, message = Names.MESSAGE) String lastName,
        Boolean singleName,
        @NotNull @Past LocalDate dateOfBirth,
        @NotNull Gender gender,
        @NotNull Long standardId,
        @Size(max = 50) String admissionNumber,
        @NotNull @Valid ParentContact parent,
        @Size(max = 500) String duplicateOverrideReason
) {

    @Builder
    public record ParentContact(
            @NotNull ParentRelationship relationship,
            @NotBlank @Size(max = 200) String fullName,
            @NotBlank @Size(max = 20) @Pattern(regexp = "^\\+?[0-9 \\-]{7,20}$", message = "Enter a valid mobile number") String mobile
    ) {
    }

    /** Letters of any script, spaces, hyphen, apostrophe and dot. */
    public static final class Names {
        public static final String PATTERN = "^[\\p{L}\\p{M}][\\p{L}\\p{M} '.\\-]*$";
        public static final String MESSAGE = "Use letters, spaces, hyphen or apostrophe only";

        private Names() {
        }
    }
}
