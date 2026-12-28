package com.student.management.students.dto.request;

import jakarta.validation.constraints.*;
import lombok.Builder;

import java.util.List;

@Builder
public record CustomFieldRequest(
        @NotNull @Pattern(regexp = "[a-z][a-z0-9_]{0,49}") String code,
        @NotBlank @Size(max = 100) @Pattern(regexp = "[^\\p{Cntrl}]+") String label,
        @NotNull @Pattern(regexp = "PERSONAL|ADDRESS|PARENTS|PREVIOUS_INSTITUTION|HEALTH|DOCUMENTS|CUSTOM") String section,
        @NotNull @Pattern(regexp = "TEXT|NUMBER|DATE|DROPDOWN") String dataType,
        @NotNull Boolean required,
        @Size(max = 300) @Pattern(regexp = "[^\\x00]*") String helpText,
        @Size(max = 200) String defaultValue,
        @Size(max = 100) List<@NotBlank @Size(max = 200) @Pattern(regexp = "[^\\p{Cntrl}]+") String> options,
        @NotNull Boolean sensitive,
        @NotNull Boolean retired,
        @NotNull @PositiveOrZero Integer sortOrder,
        @PositiveOrZero Long version) implements ProfileRequest.StrictInput {}
