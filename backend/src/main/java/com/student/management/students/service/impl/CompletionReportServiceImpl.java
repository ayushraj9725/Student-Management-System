package com.student.management.students.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.shared.context.CallerContext;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.api.ClassCatalog;
import com.student.management.students.dto.response.CompletionRow;
import com.student.management.students.dto.response.StudentProfile.Progress;
import com.student.management.students.entity.Student;
import com.student.management.students.enums.StudentStatus;
import com.student.management.students.mapper.StudentMapper;
import com.student.management.students.repository.StudentRepository;
import com.student.management.students.security.SectionPermissionPolicy;
import com.student.management.students.security.StudentSection;
import com.student.management.students.service.CompletionReportService;
import com.student.management.students.service.ProfileCompletionService;
import com.student.management.students.validation.ProfileRequirements;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class CompletionReportServiceImpl implements CompletionReportService {
    private final PermissionChecker perm;
    private final StudentRepository students;
    private final ClassCatalog standards;
    private final ProfileCompletionService completion;
    private final StudentMapper mapper;

    /** Health is an optional checklist, not a registration gap. Include it only on explicit request. */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<CompletionRow> report(String slug, String section, Long standardId, StudentStatus status, int page, int size) {
        var caller = CallerContext.require(slug, false);
        var org = caller.organizationId();
        var allowed = SectionPermissionPolicy.readableSections(SectionPermissionPolicy.heldBy(perm));
        if (section == null) allowed.remove(StudentSection.HEALTH);
        else {
            var requested = Arrays.stream(StudentSection.values()).filter(s -> s.path().equals(section) || s.code().equals(section))
                    .findFirst().orElseThrow(() -> new BadRequestException("Invalid profile section."));
            allowed.retainAll(Set.of(requested));
        }
        if (allowed.isEmpty()) throw new ForbiddenException("No permitted sections for the completion report.");
        if (standardId != null && standardId <= 0) throw new BadRequestException("Invalid standard ID.");
        var result = students.incomplete(org, standardId, status, allowed.stream().map(Enum::name).toList(),
                allowed.stream().map(StudentSection::fieldSection).toList(), allowed.contains(StudentSection.DOCUMENTS),
                LocalDate.now(), CallerContext.page(page, size));
        var names = standards.names(org, result.getContent().stream().map(Student::getStandardId).toList());
        var progress = completion.liveSections(org, result.getContent().stream().map(Student::getId).toList());
        log.debug("operation=student_completion_report organizationId={} userId={} results={}", org, caller.userId(), result.getNumberOfElements());
        return PageResponse.of(result, student -> {
            var sections = progress.get(student.getId());
            int percent = ProfileRequirements.hasRequiredSections(sections)
                    ? ProfileRequirements.overall(sections).percent() : student.getCompletionPercent();
            var missing = new LinkedHashMap<String, Progress>();
            sections.forEach((key, score) -> {
                if (allowed.contains(key) && !score.missingItems().isEmpty()) missing.put(key.path(), score);
            });
            return mapper.completionRow(student, names.get(student.getStandardId()), percent, missing);
        });
    }
}
