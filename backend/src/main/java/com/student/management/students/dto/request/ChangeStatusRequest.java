package com.student.management.students.dto.request;

import com.student.management.students.enums.StudentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record ChangeStatusRequest(
        @NotNull StudentStatus status,
        @Size(max = 500) String reason,
        @NotNull Long version
) {
}
