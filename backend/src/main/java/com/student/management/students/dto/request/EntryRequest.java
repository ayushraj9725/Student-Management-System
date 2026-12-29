package com.student.management.students.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Builder;
import java.util.Map;
import java.util.Set;

public final class EntryRequest {
    private EntryRequest() {}

    @Builder
    public record Section(@NotNull Map<String, Object> data, Map<String, Object> customValues)
            implements ProfileRequest.StrictInput {}

    @Builder
    public record Draft(@PositiveOrZero Long version, @NotNull CreateStudentRequest student,
                        @NotNull @Size(max = 7) Map<String, @Valid @NotNull Section> sections,
                        @NotBlank @Size(max = 30) String step, @NotNull @Size(max = 7) Set<@NotBlank @Size(max = 30) String> saved)
            implements ProfileRequest.StrictInput {}

    @Builder
    public record Confirm(@NotNull @PositiveOrZero Long version, @Size(max = 500) String duplicateOverrideReason)
            implements ProfileRequest.StrictInput {}
}
