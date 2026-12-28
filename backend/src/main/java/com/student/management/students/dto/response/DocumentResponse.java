package com.student.management.students.dto.response;

import lombok.Builder;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

public final class DocumentResponse {
    private DocumentResponse() {}

    @Builder
    public record Type(Long id, String name, String requirement, String conditionCode, String conditionNote,
                       boolean sensitive, boolean active, int sortOrder, long version, boolean studentPhoto) {}

    @Builder
    public record Policy(boolean separateReviewer, long version, long storageBytes) {}

    @Builder
    public record Checklist(Long version, List<Item> items) {}

    @Builder
    public record Item(Type type, boolean required, Long documentId, String status, FileVersion file) {}

    @Builder
    public record FileVersion(Long id, boolean current, String fileName, String contentType, long sizeBytes,
                              Long uploadedBy, ZonedDateTime uploadedAt, String documentNumber, LocalDate issueDate,
                              LocalDate expiryDate, String status, Long reviewedBy, ZonedDateTime reviewedAt,
                              String rejectionReason) {}

    @Builder
    public record Change(Long version, Long documentId, FileVersion file) {}

    @Builder
    public record Link(String url, ZonedDateTime expiresAt) {}

    @Builder
    public record Download(byte[] bytes, String contentType, String fileName) {}
}
