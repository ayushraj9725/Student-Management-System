package com.student.management.students.service.impl;

import com.student.management.shared.dto.PageResponse;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.platform.api.OrganizationDirectory;
import com.student.management.students.dto.request.ProfileRequest;
import com.student.management.students.dto.response.StudentProfile.*;
import com.student.management.students.exception.ProfileValidationException;
import com.student.management.students.mapper.StudentMapper;
import com.student.management.students.service.*;
import com.student.management.students.util.StudentWriteLog;
import com.student.management.students.validation.ProfileFields;
import com.student.management.students.entity.Student;
import com.student.management.students.repository.StudentRepository;
import com.student.management.students.security.SectionPermissionPolicy;
import com.student.management.students.security.StudentSection;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.*;

import static com.student.management.students.security.StudentSection.*;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudentProfileServiceImpl implements StudentProfileService {
    private final StudentRepository students;
    private final StudentDirectoryService directory;
    private final ProfileSectionService sections;
    private final CustomAnswerService answers;
    private final LookupService lookups;
    private final HealthSectionService health;
    private final StudentHistoryService history;
    private final ProfileCompletionService completion;
    private final PermissionChecker perm;
    private final OrganizationDirectory organizations;
    private final StudentMapper mapper;
    private final EntityManager em;

    /** Validate the slug and section before loading a student. Reads never lock or mutate the profile. */
    @Override
    public Section read(String slug, Long id, String path) {
        var caller = CallerContext.require(slug, false);
        var section = Arrays.stream(StudentSection.values()).filter(candidate -> candidate.path().equals(path))
                .findFirst().orElseThrow(() -> new ResourceNotFoundException("Section not found."));
        var held = permissions();
        if (!SectionPermissionPolicy.canRead(section, held)) throw denied(caller, id, "student_section_read", section);
        var student = directory.requireStudent(caller, id);
        boolean editable = SectionPermissionPolicy.canUpdate(section, held);
        boolean college = false;
        if (editable || section == PREVIOUS) {
            var institution = institution(caller);
            editable = editable && !institution.suspended();
            college = institution.college();
        }
        var data = sections.read(student, section, section == PARENTS && perm.has("rbac:manage"));
        var customFields = answers.read(student, section);
        log.debug("operation=student_section_read outcome=success organizationId={} userId={} studentId={} section={}",
                caller.organizationId(), caller.userId(), id, section);
        return sections.response(student, section, editable, college, data, customFields);
    }

    private OrganizationDirectory.Institution institution(Caller caller) {
        return organizations.findInstitution(caller.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("School not found."));
    }

    /** Serialize edits on one tenant's student. A stale version cannot overwrite a newer section or its history. */
    @Override
    @Transactional
    public Section save(String slug, Long id, ProfileRequest.Edit<?> request) {
        var caller = CallerContext.require(slug, true);
        var section = sections.section(request.data());
        try {
            if (!SectionPermissionPolicy.canUpdate(section, permissions())) {
                throw new ForbiddenException("You do not have permission for this section.");
            }
            var student = students.lockProfile(caller.organizationId(), id)
                    .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
            if (!student.getVersion().equals(request.version())) throw new ObjectOptimisticLockingFailureException(Student.class, id);
            return applyEdit(caller, student, section, request);
        } catch (RuntimeException ex) {
            reportFailure(caller, id, section, ex);
            throw ex;
        }
    }

    /** Commit the merged section, completion and audit trail together; report the version after flushing. */
    private Section applyEdit(Caller caller, Student student, StudentSection section, ProfileRequest.Edit<?> request) {
        var changes = new ArrayList<ProfileFields.Change>();
        var snapshot = completion.prepare(student, section);
        boolean admin = section == PARENTS && perm.has("rbac:manage");
        var data = sections.edit(student, request.data(), changes, admin, snapshot);
        lookups.validateChanges(caller.organizationId(), changes);
        var customFields = answers.edit(student, section, data, request.customValues(), changes);
        history.record(caller, student.getId(), section, changes, request.reason());
        completion.refresh(student, snapshot);
        if (!changes.isEmpty()) student.setUpdatedAt(ZonedDateTime.now());
        em.flush();
        int count = changes.size();
        StudentWriteLog.afterCommit(() -> log.info("operation=student_section_save outcome=success organizationId={} userId={} studentId={} section={} changes={}",
                caller.organizationId(), caller.userId(), student.getId(), section, count));
        return sections.response(student, section, true, section == PREVIOUS && institution(caller).college(), data, customFields);
    }

    @Override
    public PageResponse<Measurement> measurements(String slug, Long id, int page, int size) {
        var caller = CallerContext.require(slug, false);
        if (!SectionPermissionPolicy.canRead(HEALTH, permissions())) {
            throw denied(caller, id, "student_measurements", HEALTH);
        }
        var student = directory.requireStudent(caller, id);
        var result = health.measurements(student, CallerContext.page(page, size));
        log.debug("operation=student_measurements outcome=success organizationId={} userId={} studentId={} results={}",
                caller.organizationId(), caller.userId(), id, result.content().size());
        return result;
    }

    /** Return the overall score, but never expose missing items from an unreadable section. */
    @Override
    public Completion completion(String slug, Long id) {
        var caller = CallerContext.require(slug, false);
        var result = completion.read(directory.requireStudent(caller, id), SectionPermissionPolicy.readableSections(permissions()));
        log.debug("operation=student_completion outcome=success organizationId={} userId={} studentId={}", caller.organizationId(), caller.userId(), id);
        return result;
    }

    /** Require a visible student and at least one readable section before querying audit records. */
    @Override
    public PageResponse<Change> history(String slug, Long id, int page, int size) {
        var caller = CallerContext.require(slug, false);
        var readable = SectionPermissionPolicy.readableSections(permissions());
        if (readable.isEmpty()) throw denied(caller, id, "student_history", null);
        directory.requireStudent(caller, id);
        return history.read(caller, id, readable, perm.has("rbac:manage"), page, size);
    }

    /** Same-school father/mother mobile matches are suggestions, not confirmed family links. */
    @Override
    public PageResponse<Sibling> siblings(String slug, Long id, int page, int size) {
        var caller = CallerContext.require(slug, false);
        if (!SectionPermissionPolicy.canRead(PARENTS, permissions())) {
            throw denied(caller, id, "student_siblings", PARENTS);
        }
        directory.requireStudent(caller, id);
        var matches = students.siblings(caller.organizationId(), id, CallerContext.page(page, size));
        log.debug("operation=student_siblings outcome=success organizationId={} userId={} studentId={} results={}",
                caller.organizationId(), caller.userId(), id, matches.getNumberOfElements());
        return PageResponse.of(matches, mapper::sibling);
    }

    private ForbiddenException denied(Caller caller, Long id, String operation, StudentSection section) {
        log.warn("operation={} outcome=rejected organizationId={} userId={} studentId={} section={} reason=missing_permission",
                operation, caller.organizationId(), caller.userId(), id, section);
        return new ForbiddenException("You do not have permission for this section.");
    }

    private void reportFailure(Caller caller, Long id, StudentSection section, RuntimeException failure) {
        String reason = switch (failure) {
            case ProfileValidationException validation -> validation.code();
            case BadRequestException ignored -> "invalid_field";
            case ForbiddenException ignored -> "missing_permission";
            case ResourceNotFoundException ignored -> "not_found";
            case ObjectOptimisticLockingFailureException ignored -> "stale_version";
            default -> null;
        };
        if (reason == null) {
            log.error("operation=student_section_save outcome=failed organizationId={} userId={} studentId={} section={} error={}",
                    caller.organizationId(), caller.userId(), id, section, failure.getClass().getSimpleName());
        } else {
            log.warn("operation=student_section_save outcome=rejected organizationId={} userId={} studentId={} section={} reason={}",
                    caller.organizationId(), caller.userId(), id, section, reason);
        }
    }

    private Set<String> permissions() {
        return SectionPermissionPolicy.heldBy(perm);
    }
}
