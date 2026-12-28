package com.student.management.students.dto.request;

import jakarta.validation.constraints.*;
import lombok.Builder;

@Builder
public record LookupRequest(
        @NotNull @Pattern(regexp = "[A-Z][A-Z0-9_]{0,39}") String code,
        @NotBlank @Size(max = 150) @Pattern(regexp = "[^\\p{Cntrl}]+") String label,
        @NotNull Boolean active,
        @NotNull @PositiveOrZero Integer sortOrder,
        @PositiveOrZero Long version) implements ProfileRequest.StrictInput {}
