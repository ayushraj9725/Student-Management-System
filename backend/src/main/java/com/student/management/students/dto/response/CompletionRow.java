package com.student.management.students.dto.response;

import com.student.management.students.dto.response.StudentProfile.Progress;
import com.student.management.students.enums.StudentStatus;
import lombok.Builder;

import java.util.Map;

@Builder
public record CompletionRow(Long id, String studentCode, String fullName, Long standardId, String standardName,
                            StudentStatus status, int completionPercent, Map<String, Progress> sections) {}
