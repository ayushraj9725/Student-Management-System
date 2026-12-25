package com.student.management.students.dto;

import com.student.management.students.enums.StudentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangeStatusRequest(
        @NotNull StudentStatus status,
        @Size(max = 500) String reason,
        @NotNull Long version
) {
}
