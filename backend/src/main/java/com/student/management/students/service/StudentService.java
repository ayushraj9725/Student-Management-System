package com.student.management.students.service;

import com.student.management.communication.dto.response.PageResponse;
import com.student.management.communication.service.CallerContext;
import com.student.management.communication.service.CallerContext.Caller;
import com.student.management.exception.BadRequestException;
import com.student.management.exception.DuplicateResourceException;
import com.student.management.exception.ForbiddenException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.security.service.RbacAuthorizationService;
import com.student.management.students.dto.ChangeStatusRequest;
import com.student.management.students.dto.CreateStudentRequest;
import com.student.management.students.dto.DuplicateCheckRequest;
import com.student.management.students.dto.DuplicateMatch;
import com.student.management.students.dto.StudentResponse;
import com.student.management.students.entity.*;
import com.student.management.students.enums.StudentStatus;
import com.student.management.students.repository.*;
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
import java.util.Collection;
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
public class StudentService {

    private static final int MAX_DUPLICATE_MATCHES = 5;
    private static final Map<StudentStatus, Set<StudentStatus>> ALLOWED_CHANGES = Map.of(
            APPLICANT, Set.of(ACTIVE, WITHDRAWN),
            ACTIVE, Set.of(INACTIVE, TC_ISSUED, PASSED_OUT, WITHDRAWN),
            INACTIVE, Set.of(ACTIVE));

    private final StudentRepository students;
    private final StudentStandardRepository standards;
    private final ParentDetailsRepository parents;
    private final PersonalDetailsRepository personals;
    private final AddressDetailsRepository addresses;
    private final EmergencyContactRepository emergencyContacts;
    private final PreviousInstitutionRepository previousInstitutions;
    private final HealthDetailsRepository healths;
    private final StudentStatusHistoryRepository statusHistory;
    private final StudentDuplicateOverrideRepository duplicateOverrides;
    private final RbacAuthorizationService perm;
    private final EntityManager em;

    @Transactional
    public StudentResponse create(String slug, CreateStudentRequest request) {
        Caller caller = CallerContext.require(slug, true);
        Long orgId = caller.organizationId();
        boolean singleName = Boolean.TRUE.equals(request.singleName());
        if (!singleName && isBlank(request.lastName())) {
            throw reject("student_create", "last_name_required", caller, "Last name is required unless the student has a single name.");
        }
        StudentStandard standard = standards.findByIdAndOrganizationId(request.standardId(), orgId)
                .filter(StudentStandard::isActive)
                .orElseThrow(() -> reject("student_create", "invalid_standard", caller, "Select a valid class or course."));
        String admissionNumber = isBlank(request.admissionNumber()) ? null : request.admissionNumber().trim();
        if (admissionNumber != null && students.existsByOrganizationIdAndAdmissionNumber(orgId, admissionNumber)) {
            throw conflict("student_create", "duplicate_admission_number", caller, "This admission number is already used.");
        }
        String mobile = PhoneNumbers.normalize(request.parent().mobile());
        String firstName = request.firstName().trim();
        List<Student> matches = students.findPossibleDuplicates(orgId, request.dateOfBirth(),
                firstName.toLowerCase(), mobile, PageRequest.of(0, MAX_DUPLICATE_MATCHES));
        String overrideReason = isBlank(request.duplicateOverrideReason()) ? null : request.duplicateOverrideReason().trim();
        if (!matches.isEmpty() && overrideReason == null) {
            String codes = matches.stream().map(Student::getStudentCode).collect(Collectors.joining(", "));
            throw conflict("student_create", "possible_duplicate", caller,
                    "Possible duplicate of " + codes + ". Save again with a reason to confirm this is a different student.");
        }

        Student student = new Student();
        student.setOrganizationId(orgId);
        student.setStudentCode("TMP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        student.setAdmissionNumber(admissionNumber);
        student.setStatus(ACTIVE);
        student.setStandardId(standard.getId());
        student.setFirstName(firstName);
        student.setMiddleName(blankToNull(request.middleName()));
        student.setLastName(blankToNull(request.lastName()));
        student.setSingleName(singleName);
        student.setFullName(fullName(student));
        student.setDateOfBirth(request.dateOfBirth());
        student.setGender(request.gender().name());
        Student saved = students.save(student);
        saved.setStudentCode(String.format("STU-%06d", saved.getId()));

        saveEmptySections(orgId, saved.getId());
        ParentDetails parent = new ParentDetails();
        parent.setOrganizationId(orgId);
        parent.setStudentId(saved.getId());
        parent.setRelationship(request.parent().relationship().name());
        parent.setFullName(request.parent().fullName().trim());
        parent.setMobile(mobile);
        parent.setPrimary(true);
        parents.save(parent);
        saveHistory(orgId, saved.getId(), null, ACTIVE, null, caller.userId());
        for (Student match : matches) {
            StudentDuplicateOverride override = new StudentDuplicateOverride();
            override.setOrganizationId(orgId);
            override.setStudentId(saved.getId());
            override.setMatchedStudentId(match.getId());
            override.setReason(overrideReason);
            override.setOverriddenBy(caller.userId());
            override.setOverriddenAt(ZonedDateTime.now());
            duplicateOverrides.save(override);
        }
        em.flush();

        log.info("operation=student_create outcome=success organizationId={} userId={} studentId={} studentCode={} duplicateOverride={}",
                orgId, caller.userId(), saved.getId(), saved.getStudentCode(), !matches.isEmpty());
        return StudentResponse.of(saved, standard.getName());
    }

    @Transactional(readOnly = true)
    public PageResponse<StudentResponse> search(String slug, String q, StudentStatus status, Long standardId,
                                                int page, int size) {
        Caller caller = CallerContext.require(slug, false);
        String text = q == null ? "" : q.trim();
        String prefix = text.toLowerCase().replaceAll("[%_\\\\]", "") + "%";
        String mobile = text.isEmpty() ? "" : PhoneNumbers.normalize(text);
        Page<Student> result = students.search(caller.organizationId(), status, standardId, text, prefix,
                mobile == null ? "" : mobile, CallerContext.page(page, size));
        Map<Long, String> names = standardNames(caller.organizationId(), result.getContent().stream().map(Student::getStandardId).toList());
        log.debug("operation=student_search organizationId={} userId={} results={}", caller.organizationId(),
                caller.userId(), result.getTotalElements());
        return PageResponse.of(result, s -> StudentResponse.of(s, names.get(s.getStandardId())));
    }

    @Transactional(readOnly = true)
    public StudentResponse get(String slug, Long id) {
        Caller caller = CallerContext.require(slug, false);
        Student student = find(caller, id);
        return StudentResponse.of(student, standardNames(caller.organizationId(), List.of(student.getStandardId())).get(student.getStandardId()));
    }

    @Transactional(readOnly = true)
    public List<DuplicateMatch> duplicateCheck(String slug, DuplicateCheckRequest request) {
        Caller caller = CallerContext.require(slug, false);
        List<Student> matches = students.findPossibleDuplicates(caller.organizationId(), request.dateOfBirth(),
                request.firstName().trim().toLowerCase(), PhoneNumbers.normalize(request.parentMobile()),
                PageRequest.of(0, MAX_DUPLICATE_MATCHES));
        Map<Long, String> names = standardNames(caller.organizationId(), matches.stream().map(Student::getStandardId).toList());
        log.info("operation=student_duplicate_check outcome=success organizationId={} userId={} matches={}",
                caller.organizationId(), caller.userId(), matches.size());
        return matches.stream().map(s -> new DuplicateMatch(s.getId(), s.getStudentCode(), s.getFullName(),
                s.getDateOfBirth(), s.getStandardId(), names.get(s.getStandardId()))).toList();
    }

    @Transactional
    public StudentResponse changeStatus(String slug, Long id, ChangeStatusRequest request) {
        Caller caller = CallerContext.require(slug, true);
        Student student = find(caller, id);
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
        saveHistory(caller.organizationId(), id, from, to, blankToNull(request.reason()), caller.userId());
        em.flush();
        log.info("operation=student_status outcome=success organizationId={} userId={} studentId={} from={} to={}",
                caller.organizationId(), caller.userId(), id, from, to);
        return StudentResponse.of(student, standardNames(caller.organizationId(), List.of(student.getStandardId())).get(student.getStandardId()));
    }

    private Student find(Caller caller, Long id) {
        return students.findByIdAndOrganizationIdAndPseudonymisedAtIsNull(id, caller.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
    }

    private Map<Long, String> standardNames(Long orgId, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return standards.findAllByOrganizationIdAndIdIn(orgId, Set.copyOf(ids)).stream()
                .collect(Collectors.toMap(StudentStandard::getId, StudentStandard::getName, (a, b) -> a));
    }

    private void saveEmptySections(Long orgId, Long studentId) {
        PersonalDetails personal = new PersonalDetails();
        personal.setOrganizationId(orgId);
        personal.setStudentId(studentId);
        personals.save(personal);
        AddressDetails address = new AddressDetails();
        address.setOrganizationId(orgId);
        address.setStudentId(studentId);
        addresses.save(address);
        EmergencyContact emergency = new EmergencyContact();
        emergency.setOrganizationId(orgId);
        emergency.setStudentId(studentId);
        emergencyContacts.save(emergency);
        PreviousInstitution previous = new PreviousInstitution();
        previous.setOrganizationId(orgId);
        previous.setStudentId(studentId);
        previousInstitutions.save(previous);
        HealthDetails health = new HealthDetails();
        health.setOrganizationId(orgId);
        health.setStudentId(studentId);
        healths.save(health);
    }

    private void saveHistory(Long orgId, Long studentId, StudentStatus from, StudentStatus to, String reason, Long userId) {
        StudentStatusHistory history = new StudentStatusHistory();
        history.setOrganizationId(orgId);
        history.setStudentId(studentId);
        history.setFromStatus(from == null ? null : from.name());
        history.setToStatus(to.name());
        history.setReason(reason);
        history.setChangedBy(userId);
        history.setChangedAt(ZonedDateTime.now());
        statusHistory.save(history);
    }

    private static String fullName(Student s) {
        return java.util.stream.Stream.of(s.getFirstName(), s.getMiddleName(), s.getLastName())
                .filter(part -> part != null && !part.isBlank()).collect(Collectors.joining(" "));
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