package com.student.management.students.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record DuplicateCheckRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotNull @Past LocalDate dateOfBirth,
        @NotBlank @Size(max = 20) String parentMobile
) {
}
