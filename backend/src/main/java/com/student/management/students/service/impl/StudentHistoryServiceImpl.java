package com.student.management.students.service.impl;

import com.student.management.iam.api.PermissionChecker;
import com.student.management.shared.dto.PageResponse;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.dto.response.StudentProfile.Change;
import com.student.management.students.exception.ProfileValidationException;
import com.student.management.students.mapper.ProfileMapper;
import com.student.management.students.service.StudentHistoryService;
import com.student.management.students.validation.ProfileFields;
import com.student.management.students.repository.StudentChangeLogRepository;
import com.student.management.students.security.StudentPermissions;
import com.student.management.students.security.StudentSection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class StudentHistoryServiceImpl implements StudentHistoryService {
    private static final Set<String> IDENTITY = Set.of("personal.firstName", "personal.middleName", "personal.lastName",
            "personal.singleName", "personal.dateOfBirth", "personal.gender");
    private final StudentChangeLogRepository history;
    private final PermissionChecker perm;
    private final ProfileMapper mapper;

    /** Apply section and custody permissions before pagination so totals cannot leak restricted changes. */
    @Override
    public PageResponse<Change> read(Caller caller, Long id, Set<StudentSection> allowed, boolean admin, int page, int size) {
        var readable = allowed.stream().map(StudentSection::code).collect(Collectors.toSet());
        boolean counselling = allowed.contains(StudentSection.HEALTH) && perm.has(StudentPermissions.COUNSELLING);
        var rows = history.history(caller.organizationId(), id, readable, admin, counselling, CallerContext.page(page, size));
        log.debug("operation=student_history outcome=success organizationId={} userId={} studentId={} results={}",
                caller.organizationId(), caller.userId(), id, rows.getNumberOfElements());
        return PageResponse.of(rows, mapper::change);
    }

    /** Require a reason only for actual identity changes. Append history inside the profile transaction. */
    @Override
    public void record(Caller caller, Long id, StudentSection section, List<ProfileFields.Change> changes, String suppliedReason) {
        String reason = suppliedReason == null || suppliedReason.isBlank() ? null : suppliedReason.strip();
        if (reason != null && reason.indexOf(0) >= 0) throw new ProfileValidationException("invalid_reason", "Invalid reason.");
        if (reason == null && changes.stream().anyMatch(c -> IDENTITY.contains(c.fieldCode()))) {
            throw new ProfileValidationException("identity_reason_required", "A reason is required to change name, date of birth or gender.");
        }
        var now = ZonedDateTime.now();
        for (var change : changes) {
            history.save(mapper.history(caller, id, section.code(), change, reason, now));
        }
    }
}
