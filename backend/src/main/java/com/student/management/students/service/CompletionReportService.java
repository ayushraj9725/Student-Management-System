package com.student.management.students.service;

import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.response.CompletionRow;
import com.student.management.students.enums.StudentStatus;

public interface CompletionReportService {
    PageResponse<CompletionRow> report(String slug, String section, Long standardId, StudentStatus status, int page, int size);
}
