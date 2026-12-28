package com.student.management.students.service;

import java.util.List;

public interface StudentRetentionService {
    int pseudonymiseBatch(Long organizationId);

    record StoredFile(Long id, Long studentId, Long documentId, String key) {}

    List<StoredFile> pendingFiles(Long organizationId, long afterId);

    int confirmRemoval(Long organizationId, List<Long> fileIds);
}
