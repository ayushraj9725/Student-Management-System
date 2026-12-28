package com.student.management.students.service;

public interface StudentReportService {
    enum Output { PREVIEW, DOWNLOAD, EMERGENCY_CARD }

    byte[] generate(String slug, Long studentId, String sections, Output output);
}
