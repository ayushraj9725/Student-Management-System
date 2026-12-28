package com.student.management.students.dto.request;

import jakarta.validation.constraints.*;
import lombok.Builder;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

public final class DocumentRequest {
    private DocumentRequest() {}

    @Builder
    public record Type(@NotBlank @Size(max = 100) @Pattern(regexp = "[^\\p{Cc}\\p{Zl}\\p{Zp}]+") String name,
                       @NotNull @Pattern(regexp = "M|O|C") String requirement,
                       @Pattern(regexp = "PREVIOUS_SCHOOL|CATEGORY_BENEFIT") String conditionCode,
                       @Size(max = 300) String conditionNote, @NotNull Boolean sensitive, @NotNull Boolean active,
                       @NotNull @PositiveOrZero Integer sortOrder, @PositiveOrZero Long version)
            implements ProfileRequest.StrictInput {}

    @Builder
    public record Policy(@NotNull Boolean separateReviewer, @NotNull @PositiveOrZero Long version)
            implements ProfileRequest.StrictInput {}

    @Builder
    public record Upload(@NotNull @PositiveOrZero Long version, @NotNull MultipartFile file,
                         @Size(max = 100) @Pattern(regexp = "[^\\p{Cc}]*") String documentNumber,
                         @PastOrPresent LocalDate issueDate, LocalDate expiryDate) {}

    @Builder
    public record Review(@NotNull @PositiveOrZero Long version, @NotNull @Pattern(regexp = "VERIFIED|REJECTED") String status,
                         @Size(max = 500) String reason) implements ProfileRequest.StrictInput {}
}
