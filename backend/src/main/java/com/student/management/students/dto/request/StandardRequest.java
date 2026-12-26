package com.student.management.students.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/** Create or update a class or course. On update, null sortOrder or active keeps the current value. */
@Builder
public record StandardRequest(
        @NotBlank @Size(max = 100) String name,
        Integer sortOrder,
        Boolean active
) {
}
