package com.student.management.students.service.impl;

import com.student.management.students.api.ClassCatalog;
import com.student.management.students.dto.response.StudentProfile.Completion;
import com.student.management.students.dto.response.StudentProfile.Progress;
import com.student.management.students.mapper.ProfileMapper;
import com.student.management.students.service.ProfileCompletionService;
import com.student.management.students.validation.ProfileRequirements;
import com.student.management.students.entity.PersonalDetails;
import com.student.management.students.entity.PreviousInstitution;
import com.student.management.students.entity.SectionCompletion;
import com.student.management.students.entity.Student;
import com.student.management.students.repository.*;
import com.student.management.students.security.StudentSection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.student.management.students.security.StudentSection.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class ProfileCompletionServiceImpl implements ProfileCompletionService {
    private final PersonalDetailsRepository personal;
    private final AddressDetailsRepository addresses;
    private final ParentDetailsRepository parents;
    private final EmergencyContactRepository emergency;
    private final PreviousInstitutionRepository previous;
    private final ClassCatalog standards;
    private final HealthDetailsRepository health;
    private final StudentDocumentTypeRepository documents;
    private final SectionCompletionRepository completions;
    private final ProfileMapper mapper;

    private record EditSnapshot(Map<String, SectionCompletion> rows, Map<StudentSection, Progress> sections,
                                HealthDetailsRepository.Requirements requirements) implements Snapshot {
        @Override
        public void update(StudentSection section, Progress progress) {
            sections.put(section, progress);
        }

        @Override
        public void updateHealth(String specialNeeds) {
            update(HEALTH, ProfileRequirements.health(specialNeeds, requirements.consent(),
                    requirements.disabilityType(), requirements.disabilityPercent(), requirements.certificate()));
        }
    }

    /** Reuse unchanged sections. Documents, consent and first-level transfer rules can change externally. */
    @Override
    public Snapshot prepare(Student student, StudentSection editing) {
        Long org = student.getOrganizationId(), id = student.getId();
        var rows = stored(student);
        var sections = progress(student, rows);
        var facts = health.requirements(org, id);
        var snapshot = new EditSnapshot(rows, sections, facts);
        if (editing != PERSONAL) snapshot.updateHealth(facts.specialNeeds());
        if (editing != PREVIOUS && Boolean.FALSE.equals(facts.firstTimeAdmission())) {
            snapshot.update(PREVIOUS, previousProgress(student, previous.findByOrganizationIdAndStudentId(org, id)));
        }
        snapshot.update(DOCUMENTS, ProfileRequirements.documents(documents.checklist(org, id)));
        return snapshot;
    }

    /** New students have no previous completion rows. */
    @Override
    public void initialize(Student student, PersonalDetails details) {
        persist(student, Map.of(), calculate(student, details));
    }

    @Override
    public void refresh(Student student, Snapshot snapshot) {
        persist(student, snapshot.rows(), snapshot.sections());
    }

    private void persist(Student student, Map<String, SectionCompletion> rows, Map<StudentSection, Progress> sections) {
        var overall = ProfileRequirements.overall(sections);
        sections.forEach((section, progress) -> store(student, rows, section.name(), progress));
        store(student, rows, "OVERALL", overall);
        student.setCompletionPercent(overall.percent());
        student.setReadyForRegistration(overall.missingItems().isEmpty());
        log.debug("operation=student_completion_calculate outcome=calculated organizationId={} studentId={} sections={}",
                student.getOrganizationId(), student.getId(), sections.size());
    }

    /** Rebuild missing legacy rows in memory only. A GET must not write even a partial snapshot. */
    private Map<StudentSection, Progress> progress(Student student, Map<String, SectionCompletion> rows) {
        var sections = new EnumMap<StudentSection, Progress>(StudentSection.class);
        for (var section : StudentSection.values()) {
            var row = rows.get(section.name());
            if (row == null) return calculate(student, personal.findByOrganizationIdAndStudentId(student.getOrganizationId(), student.getId()));
            var missing = row.getMissingItems() == null ? List.<String>of() : row.getMissingItems().lines().toList();
            sections.put(section, new Progress(row.getPercent(), missing));
        }
        return sections;
    }

    /** Overall readiness includes restricted sections, but only readable labels are returned. */
    @Override
    public Completion read(Student student, Set<StudentSection> readable) {
        var sections = progress(student, stored(student));
        var total = ProfileRequirements.overall(sections);
        Map<String, Progress> visible = new LinkedHashMap<>();
        for (var section : readable) {
            visible.put(section == PREVIOUS ? "previous-institution" : section.code(), sections.get(section));
        }
        return mapper.completion(total, visible);
    }

    private Map<StudentSection, Progress> calculate(Student s, PersonalDetails details) {
        Long org = s.getOrganizationId(), id = s.getId();
        var institution = previous.findByOrganizationIdAndStudentId(org, id);
        var sections = new EnumMap<StudentSection, Progress>(StudentSection.class);
        sections.put(PERSONAL, ProfileRequirements.personal(s, details));
        sections.put(ADDRESS, ProfileRequirements.address(addresses.findByOrganizationIdAndStudentId(org, id)));
        sections.put(PARENTS, ProfileRequirements.parents(parents.findAllByOrganizationIdAndStudentIdOrderByRelationship(org, id),
                emergency.findByOrganizationIdAndStudentId(org, id)));
        sections.put(PREVIOUS, previousProgress(s, institution));
        sections.put(HEALTH, ProfileRequirements.health(health.findByOrganizationIdAndStudentId(org, id), details));
        sections.put(DOCUMENTS, ProfileRequirements.documents(documents.checklist(org, id)));
        return sections;
    }

    @Override
    public Progress previousProgress(Student s, PreviousInstitution institution) {
        boolean afterFirstLevel = Boolean.FALSE.equals(institution.getFirstTimeAdmission())
                && standards.afterFirstLevel(s.getOrganizationId(), s.getStandardId());
        return ProfileRequirements.previous(institution, afterFirstLevel);
    }

    private Map<String, SectionCompletion> stored(Student s) {
        return completions.findAllByOrganizationIdAndStudentId(s.getOrganizationId(), s.getId()).stream()
                .collect(Collectors.toMap(SectionCompletion::getSection, Function.identity()));
    }

    private void store(Student student, Map<String, SectionCompletion> rows, String code, Progress progress) {
        var row = rows.get(code);
        if (row == null) {
            row = mapper.newScore(student.getOrganizationId(), student.getId(), code);
        }
        mapper.updateScore(row, progress);
        if (row.getId() == null) completions.save(row);
    }
}
