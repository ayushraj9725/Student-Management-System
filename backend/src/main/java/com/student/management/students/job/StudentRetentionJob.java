package com.student.management.students.job;

import com.student.management.platform.api.OrganizationDirectory;
import com.student.management.students.service.StudentRetentionService;
import com.student.management.students.service.StudentRetentionService.StoredFile;
import com.student.management.students.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

@Component
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class StudentRetentionJob {
    private final OrganizationDirectory organizations;
    private final StudentRetentionService retention;
    private final Optional<FileStorage> storage;

    @Scheduled(cron = "${students.retention.cron:0 0 3 * * *}")
    @Transactional(propagation = Propagation.NEVER)
    public void run() {
        long after = 0, students = 0, removed = 0, failures = 0;
        while (true) {
            var schools = organizations.retentionIdsAfter(after);
            if (schools.isEmpty()) break;
            for (var org : schools) {
                try {
                    int changed;
                    while ((changed = retention.pseudonymiseBatch(org)) > 0) students += changed;
                } catch (RuntimeException ex) {
                    failures++;
                    log.error("operation=student_retention organizationId={} error={}", org, ex.getClass().getSimpleName());
                }
                long cursor = 0;
                try {
                    while (true) {
                        var pending = retention.pendingFiles(org, cursor);
                        if (pending.isEmpty()) break;
                        var purged = new ArrayList<Long>();
                        for (var file : pending) {
                            if (remove(org, file)) purged.add(file.id());
                            else failures++;
                        }
                        if (!purged.isEmpty()) removed += retention.confirmRemoval(org, purged);
                        cursor = pending.getLast().id();
                    }
                } catch (RuntimeException ex) {
                    failures++;
                    log.error("operation=student_file_retention organizationId={} error={}", org, ex.getClass().getSimpleName());
                }
            }
            after = schools.getLast();
        }
        log.info("operation=student_retention students={} filesRemoved={} failures={}", students, removed, failures);
    }

    private boolean remove(Long org, StoredFile file) {
        try {
            String prefix = "org/%d/student/%d/%d/".formatted(org, file.studentId(), file.documentId());
            String key = file.key();
            if (!key.startsWith(prefix) || !key.equals(prefix + UUID.fromString(key.substring(prefix.length())))) {
                throw new IllegalArgumentException("Invalid document key.");
            }
            storage.orElseThrow().purge(key);
            return true;
        } catch (RuntimeException ex) {
            log.error("operation=student_file_retention organizationId={} fileId={} error={}", org, file.id(), ex.getClass().getSimpleName());
            return false;
        }
    }
}
