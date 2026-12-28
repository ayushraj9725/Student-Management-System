package com.student.management.students.service.impl;

import com.student.management.shared.dto.PageResponse;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.exception.BadRequestException;
import com.student.management.exception.DuplicateResourceException;
import com.student.management.exception.ForbiddenException;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.students.api.ClassCatalog;
import com.student.management.students.dto.request.ChangeStatusRequest;
import com.student.management.students.dto.request.CreateStudentRequest;
import com.student.management.students.dto.request.DuplicateCheckRequest;
import com.student.management.students.dto.response.DuplicateMatch;
import com.student.management.students.dto.response.StudentResponse;
import com.student.management.students.entity.Student;
import com.student.management.students.enums.StudentStatus;
import com.student.management.students.mapper.StudentMapper;
import com.student.management.students.repository.*;
import com.student.management.students.service.ProfileSectionService;
import com.student.management.students.service.ProfileCompletionService;
import com.student.management.students.service.StudentDirectoryService;
import com.student.management.students.service.StudentService;
import com.student.management.students.util.PhoneNumbers;
import com.student.management.students.util.StudentNames;
import com.student.management.students.util.StudentWriteLog;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.student.management.students.enums.StudentStatus.*;

/**
 * Register, find and change the status of students. The school and the user come only from the verified
 * tenant context. Logs carry ids and the Student ID only, never personal data.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudentServiceImpl implements StudentService {

    private static final int MAX_DUPLICATE_MATCHES = 5;
    private static final Map<StudentStatus, Set<StudentStatus>> ALLOWED_CHANGES = Map.of(
            APPLICANT, Set.of(ACTIVE, WITHDRAWN),
            ACTIVE, Set.of(INACTIVE, TC_ISSUED, PASSED_OUT, WITHDRAWN),
            INACTIVE, Set.of(ACTIVE));

    private final StudentRepository students;
    private final ClassCatalog standards;
    private final StudentDirectoryService directory;
    private final ProfileSectionService sections;
    private final ProfileCompletionService completion;
    private final StudentStatusHistoryRepository statusHistory;
    private final StudentDuplicateOverrideRepository duplicateOverrides;
    private final PermissionChecker perm;
    private final StudentMapper mapper;
    private final EntityManager em;

    /** Validate the tenant's class and duplicate candidates before creating one profile and its primary contact. */
    @Override
    @Transactional
    public StudentResponse create(String slug, CreateStudentRequest request) {
        Caller caller = CallerContext.require(slug, true);
        Long orgId = caller.organizationId();
        Student student = mapper.newStudent(orgId, request);
        if (!student.isSingleName() && isBlank(student.getLastName())) {
            throw reject("student_create", "last_name_required", caller, "Last name is required unless the student has a single name.");
        }
        String standard = standards.activeName(orgId, request.standardId())
                .orElseThrow(() -> reject("student_create", "invalid_standard", caller, "Select a valid class or course."));
        String admissionNumber = student.getAdmissionNumber();
        if (admissionNumber != null && students.existsByOrganizationIdAndAdmissionNumber(orgId, admissionNumber)) {
            throw conflict("student_create", "duplicate_admission_number", caller, "This admission number is already used.");
        }
        String mobile = PhoneNumbers.normalize(request.parent().mobile());
        if (mobile == null || !mobile.matches("\\+?[0-9]{7,20}")) {
            throw reject("student_create", "invalid_contact_mobile", caller, "Enter a valid mobile number.");
        }
        List<Student> matches = students.findPossibleDuplicates(orgId, request.dateOfBirth(),
                student.getFirstName().toLowerCase(), mobile, PageRequest.of(0, MAX_DUPLICATE_MATCHES));
        String overrideReason = blankToNull(request.duplicateOverrideReason());
        if (!matches.isEmpty() && overrideReason == null) {
            String codes = matches.stream().map(Student::getStudentCode).collect(Collectors.joining(", "));
            throw conflict("student_create", "possible_duplicate", caller,
                    "Possible duplicate of " + codes + ". Save again with a reason to confirm this is a different student.");
        }

        student.setStudentCode("TMP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        student.setFullName(StudentNames.fullName(student));
        if (student.getFullName().length() > 300) {
            throw reject("student_create", "full_name_too_long", caller, "Full name cannot exceed 300 characters.");
        }
        Student saved = students.save(student);
        saved.setStudentCode(String.format("STU-%06d", saved.getId()));

        sections.initialize(saved, request.parent(), mobile);
        statusHistory.save(mapper.statusChange(caller, saved.getId(), null, ACTIVE, null, ZonedDateTime.now()));
        for (Student match : matches) {
            duplicateOverrides.save(mapper.override(caller, saved.getId(), match.getId(), overrideReason, ZonedDateTime.now()));
        }
        em.flush();

        StudentWriteLog.afterCommit(() -> log.info("operation=student_create outcome=success organizationId={} userId={} studentId={} duplicateOverride={}",
                orgId, caller.userId(), saved.getId(), !matches.isEmpty()));
        return mapper.student(saved, standard);
    }

    /** Fetch a bounded page and resolve class names in bulk, never once per student. */
    @Override
    @Transactional(readOnly = true)
    public PageResponse<StudentResponse> search(String slug, String q, StudentStatus status, Long standardId,
                                                int page, int size) {
        Caller caller = CallerContext.require(slug, false);
        String text = q == null ? "" : q.trim();
        String prefix = text.toLowerCase().replaceAll("[%_\\\\]", "") + "%";
        String mobile = text.isEmpty() ? "" : PhoneNumbers.normalize(text);
        Page<Student> result = students.search(caller.organizationId(), status, standardId, text, prefix,
                mobile == null ? "" : mobile, CallerContext.page(page, size));
        Map<Long, String> names = standards.names(caller.organizationId(), result.getContent().stream().map(Student::getStandardId).toList());
        log.debug("operation=student_search organizationId={} userId={} results={}", caller.organizationId(),
                caller.userId(), result.getTotalElements());
        var scores = completion.liveScores(caller.organizationId(), result.getContent().stream().map(Student::getId).toList());
        return PageResponse.of(result, s -> scores.containsKey(s.getId())
                ? mapper.student(s, names.get(s.getStandardId()), scores.get(s.getId())) : mapper.student(s, names.get(s.getStandardId())));
    }

    @Override
    @Transactional(readOnly = true)
    public StudentResponse get(String slug, Long id) {
        Caller caller = CallerContext.require(slug, false);
        Student student = directory.requireStudent(caller, id);
        log.debug("operation=student_get organizationId={} userId={} studentId={}", caller.organizationId(), caller.userId(), id);
        return response(student);
    }

    /** A matching contact, including a guardian, is a duplicate hint, never proof of kinship. */
    @Override
    @Transactional(readOnly = true)
    public List<DuplicateMatch> duplicateCheck(String slug, DuplicateCheckRequest request) {
        Caller caller = CallerContext.require(slug, false);
        List<Student> matches = students.findPossibleDuplicates(caller.organizationId(), request.dateOfBirth(),
                request.firstName().trim().toLowerCase(), PhoneNumbers.normalize(request.parentMobile()),
                PageRequest.of(0, MAX_DUPLICATE_MATCHES));
        Map<Long, String> names = standards.names(caller.organizationId(), matches.stream().map(Student::getStandardId).toList());
        log.debug("operation=student_duplicate_check outcome=success organizationId={} userId={} matches={}",
                caller.organizationId(), caller.userId(), matches.size());
        return matches.stream().map(s -> mapper.duplicate(s, names.get(s.getStandardId()))).toList();
    }

    /** Reject stale or forbidden transitions and record the exit reason in history, not logs. */
    @Override
    @Transactional
    public StudentResponse changeStatus(String slug, Long id, ChangeStatusRequest request) {
        Caller caller = CallerContext.require(slug, true);
        Student student = directory.requireStudent(caller, id);
        if (!student.getVersion().equals(request.version())) {
            log.warn("operation=student_status outcome=rejected reason=stale_version organizationId={} userId={} studentId={}",
                    caller.organizationId(), caller.userId(), id);
            throw new ObjectOptimisticLockingFailureException(Student.class, id);
        }
        StudentStatus from = student.getStatus();
        StudentStatus to = request.status();
        if (!ALLOWED_CHANGES.getOrDefault(from, Set.of()).contains(to)) {
            throw reject("student_status", "transition_not_allowed", caller, "Status cannot change from " + from + " to " + to + ".");
        }
        String neededPermission = to == INACTIVE ? "student:delete" : "student:update";
        if (!perm.has(neededPermission)) {
            log.warn("operation=student_status outcome=rejected reason=missing_permission organizationId={} userId={} studentId={}",
                    caller.organizationId(), caller.userId(), id);
            throw new ForbiddenException("You do not have permission to change the status to " + to + ".");
        }
        if (to.isExit() && isBlank(request.reason())) {
            throw reject("student_status", "reason_required", caller, "A reason is required when a student leaves.");
        }
        student.setStatus(to);
        student.setExitDate(to.isExit() ? LocalDate.now() : null);
        statusHistory.save(mapper.statusChange(caller, id, from, to, blankToNull(request.reason()), ZonedDateTime.now()));
        em.flush();
        StudentWriteLog.afterCommit(() -> log.info("operation=student_status outcome=success organizationId={} userId={} studentId={} from={} to={}",
                caller.organizationId(), caller.userId(), id, from, to));
        return response(student);
    }

    private StudentResponse response(Student student) {
        Long id = student.getStandardId();
        String name = standards.names(student.getOrganizationId(), List.of(id)).get(id);
        var score = completion.liveScores(student.getOrganizationId(), List.of(student.getId())).get(student.getId());
        return score == null ? mapper.student(student, name) : mapper.student(student, name, score);
    }

    private BadRequestException reject(String operation, String reason, Caller caller, String message) {
        log.warn("operation={} outcome=rejected reason={} organizationId={} userId={}", operation, reason,
                caller.organizationId(), caller.userId());
        return new BadRequestException(message);
    }

    private DuplicateResourceException conflict(String operation, String reason, Caller caller, String message) {
        log.warn("operation={} outcome=rejected reason={} organizationId={} userId={}", operation, reason,
                caller.organizationId(), caller.userId());
        return new DuplicateResourceException(message);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String blankToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }
}