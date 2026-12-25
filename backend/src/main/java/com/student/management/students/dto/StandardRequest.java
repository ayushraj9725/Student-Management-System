package com.student.management.students.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Create or update a class or course. On update, null sortOrder or active keeps the current value. */
public record StandardRequest(
        @NotBlank @Size(max = 100) String name,
        Integer sortOrder,
        Boolean active
) {
}
