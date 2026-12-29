package com.student.management.students.dto.response;

import com.student.management.students.dto.request.EntryRequest;
import lombok.Builder;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

public final class EntryResponse {
    private EntryResponse() {}

    @Builder
    public record Summary(UUID reference, long version, String name, ZonedDateTime updatedAt) {}
    @Builder
    public record File(Long typeId, String fileName) {}
    @Builder
    public record Draft(UUID reference, long version, EntryRequest.Draft entry, List<File> files) {}
    @Builder
    public record Options(List<FieldResponse.Definition> fields, List<DocumentResponse.Type> types) {}
}
