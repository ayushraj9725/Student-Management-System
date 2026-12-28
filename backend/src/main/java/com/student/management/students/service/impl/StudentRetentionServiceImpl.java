package com.student.management.students.service.impl;

import com.student.management.students.entity.Student;
import com.student.management.students.enums.StudentStatus;
import com.student.management.students.repository.StudentDocumentFileRepository;
import com.student.management.students.repository.StudentRetentionRepository;
import com.student.management.students.service.StudentRetentionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StudentRetentionServiceImpl implements StudentRetentionService {
    private static final PageRequest BATCH = PageRequest.of(0, 50);
    private static final LocalDate PLACEHOLDER = LocalDate.of(2000, 1, 1);
    private static final List<StudentStatus> EXITS = Arrays.stream(StudentStatus.values()).filter(StudentStatus::isExit).toList();
    private final StudentRetentionRepository retention;
    private final StudentDocumentFileRepository files;

    /** Lock the same rows as profile and document edits. No storage calls until the batch commits. */
    @Override
    @Transactional
    public int pseudonymiseBatch(Long organizationId) {
        var now = ZonedDateTime.now();
        var ids = retention.lockExpired(organizationId, EXITS, now.toLocalDate().minusYears(3), BATCH)
                .stream().map(Student::getId).toList();
        if (ids.isEmpty()) return 0;
        retention.personal(organizationId, ids);
        retention.addresses(organizationId, ids);
        retention.parents(organizationId, ids);
        retention.emergency(organizationId, ids);
        retention.pickup(organizationId, ids);
        retention.previous(organizationId, ids);
        retention.health(organizationId, ids);
        retention.measurements(organizationId, ids, PLACEHOLDER);
        retention.answers(organizationId, ids);
        retention.completion(organizationId, ids);
        retention.changes(organizationId, ids);
        retention.history(organizationId, ids);
        retention.overrides(organizationId, ids);
        retention.documents(organizationId, ids);
        retention.files(organizationId, ids);
        int changed = retention.finish(organizationId, ids, PLACEHOLDER, now);
        if (changed != ids.size()) throw new IllegalStateException("Student retention batch changed during processing.");
        return changed;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoredFile> pendingFiles(Long organizationId, long afterId) {
        return files.pendingRemoval(organizationId, afterId, BATCH);
    }

    @Override
    @Transactional
    public int confirmRemoval(Long organizationId, List<Long> fileIds) {
        return files.confirmRemoval(organizationId, fileIds);
    }
}
