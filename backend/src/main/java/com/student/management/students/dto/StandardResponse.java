package com.student.management.students.dto;

import com.student.management.students.entity.StudentStandard;

public record StandardResponse(Long id, String name, int sortOrder, boolean active) {

    public static StandardResponse of(StudentStandard s) {
        return new StandardResponse(s.getId(), s.getName(), s.getSortOrder(), s.isActive());
    }
}
