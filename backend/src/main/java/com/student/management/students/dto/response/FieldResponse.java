package com.student.management.students.dto.response;

import lombok.Builder;

import java.util.List;

public final class FieldResponse {
    private FieldResponse() {}

    @Builder
    public record Definition(String code, String label, String section, String dataType, boolean required,
                             String helpText, String defaultValue, List<String> options, boolean sensitive,
                             boolean retired, int sortOrder, long version) {}

    @Builder
    public record Answer(Definition field, String value, boolean suggested) {}

    @Builder
    public record Choice(String listCode, String code, String label, boolean global, boolean active,
                         int sortOrder, long version) {}
}
