package com.student.management.students.dto.response;

import lombok.Builder;

@Builder
public record StandardResponse(Long id, String name, int sortOrder, boolean active) {}
