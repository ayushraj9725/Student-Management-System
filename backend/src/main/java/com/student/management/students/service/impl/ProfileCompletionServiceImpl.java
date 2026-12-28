package com.student.management.students.service.impl;

import com.student.management.students.api.ClassCatalog;
import com.student.management.students.dto.response.StudentProfile.Completion;
import com.student.management.students.dto.response.StudentProfile.Progress;
import com.student.management.students.mapper.ProfileMapper;
import com.student.management.students.service.ProfileCompletionService;
import com.student.management.students.validation.CustomRequirements;
import com.student.management.students.validation.ProfileRequirements;
import com.student.management.students.validation.DocumentRules;
import com.student.management.students.repository.StudentDocumentTypeRepository.Row;
import com.student.management.students.entity.HealthDetails;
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

import java.time.LocalDate;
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
    private final CustomFieldValueRepository customValues;
    private final ProfileMapper mapper;

    private record EditSnapshot(Map<String, SectionCompletion> rows, Map<StudentSection, Progress> sections,
                                HealthDetailsRepository.Requirements requirements, List<Row> checklist) implements Snapshot {
        @Override
        public void update(StudentSection section, Progress progress) {
            sections.put(section, progress);
        }

        @Override
        public void updateHealth(String specialNeeds) {
            update(HEALTH, ProfileRequirements.health(specialNeeds, requirements.consent(),
                    requirements.disabilityType(), requirements.disabilityPercent(), requirements.certificate()));
        }

        @Override
        public void updateHealth(HealthDetails details) {
            update(HEALTH, ProfileRequirements.health(requirements.specialNeeds(), details.getEmergencyTreatmentConsent(),
                    details.getDisabilityType(), details.getDisabilityPercent(), details.getDisabilityCertificateDetails()));
        }

        @Override
        public void updateDocumentCondition(StudentSection section, Boolean value) {
            update(DOCUMENTS, documentScore(checklist.stream().map(row -> new Row(row.studentId(), row.type(),
                    row.documentId(), row.status(), row.expiryDate(),
                    section == PREVIOUS ? value : row.firstTimeAdmission(),
                    section == PERSONAL ? value : row.categoryBenefitClaimed())).toList()));
        }
    }

    /** Reuse unchanged sections. Documents, consent and first-level transfer rules can change externally. */
    @Override
    public Snapshot prepare(Student student, StudentSection editing) {
        Long org = student.getOrganizationId(), id = student.getId();
        var rows = stored(student);
        var sections = progress(student, rows);
        var facts = health.requirements(org, id);
        var snapshot = new EditSnapshot(rows, sections, facts, documents.checklist(org, List.of(id)));
        if (editing != PERSONAL && editing != HEALTH) snapshot.updateHealth(facts.specialNeeds());
        if (editing != PREVIOUS && Boolean.FALSE.equals(facts.firstTimeAdmission())) {
            snapshot.update(PREVIOUS, previousProgress(student, previous.findByOrganizationIdAndStudentId(org, id)));
        }
        snapshot.update(DOCUMENTS, documentScore(snapshot.checklist()));
        return snapshot;
    }

    /** New students have no previous completion rows. */
    @Override
    public void initialize(Student student, PersonalDetails details) {
        var sections = calculateProfile(student, details);
        sections.put(DOCUMENTS, documentScore(documents.list(student.getOrganizationId()).stream()
                .map(type -> new Row(student.getId(), type, null, null, null, null, details.getCategoryBenefitClaimed())).toList()));
        persist(student, Map.of(), sections);
    }

    @Override
    public void refresh(Student student, Snapshot snapshot) {
        persist(student, snapshot.rows(), snapshot.sections());
    }

    private void persist(Student student, Map<String, SectionCompletion> rows, Map<StudentSection, Progress> sections) {
        sections.forEach((section, progress) -> store(student, rows, section.name(), progress));
        includeCustomFields(student, sections);
        var overall = ProfileRequirements.overall(sections);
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
            if (section == CUSTOM) continue;
            var row = rows.get(section.name());
            if (row == null) return calculateProfile(student, personal.findByOrganizationIdAndStudentId(student.getOrganizationId(), student.getId()));
            var missing = row.getMissingItems() == null ? List.<String>of() : row.getMissingItems().lines().toList();
            sections.put(section, new Progress(row.getPercent(), missing));
        }
        return sections;
    }

    /** Health progress is visible to Health readers but never blocks registration. */
    @Override
    public Completion read(Student student, Set<StudentSection> readable) {
        var sections = progress(student, stored(student));
        sections.put(DOCUMENTS, documentScore(documents.checklist(student.getOrganizationId(), List.of(student.getId()))));
        includeCustomFields(student, sections);
        var total = ProfileRequirements.overall(sections);
        Map<String, Progress> visible = new LinkedHashMap<>();
        for (var section : readable) {
            if (!sections.containsKey(section)) continue;
            visible.put(section.path(), sections.get(section));
        }
        return mapper.completion(total, visible);
    }

    private void includeCustomFields(Student student, Map<StudentSection, Progress> sections) {
        var required = customValues.requirements(student.getOrganizationId(), List.of(student.getId()));
        new CustomRequirements(required).include(student.getId(), sections);
    }

    private Map<StudentSection, Progress> calculateProfile(Student s, PersonalDetails details) {
        Long org = s.getOrganizationId(), id = s.getId();
        var institution = previous.findByOrganizationIdAndStudentId(org, id);
        var sections = new EnumMap<StudentSection, Progress>(StudentSection.class);
        sections.put(PERSONAL, ProfileRequirements.personal(s, details));
        sections.put(ADDRESS, ProfileRequirements.address(addresses.findByOrganizationIdAndStudentId(org, id)));
        sections.put(PARENTS, ProfileRequirements.parents(parents.findAllByOrganizationIdAndStudentIdOrderByRelationship(org, id),
                emergency.findByOrganizationIdAndStudentId(org, id)));
        sections.put(PREVIOUS, previousProgress(s, institution));
        sections.put(HEALTH, ProfileRequirements.health(health.findByOrganizationIdAndStudentId(org, id), details));
        return sections;
    }

    private static Progress documentScore(List<Row> checklist) {
        LocalDate today = LocalDate.now();
        return ProfileRequirements.documents(checklist.stream().map(row -> DocumentRules.check(row, today)).toList());
    }

    /** Expiry and settings changes affect every view immediately, without writing on GET or loading each profile. */
    @Override
    public Map<Long, Progress> liveScores(Long organizationId, List<Long> studentIds) {
        var scores = new HashMap<Long, Progress>();
        liveSections(organizationId, studentIds).forEach((id, sections) -> {
            if (ProfileRequirements.hasRequiredSections(sections)) scores.put(id, ProfileRequirements.overall(sections));
        });
        return scores;
    }

    @Override
    public Map<Long, Map<StudentSection, Progress>> liveSections(Long organizationId, List<Long> studentIds) {
        if (studentIds.isEmpty()) return Map.of();
        var rows = completions.scores(organizationId, studentIds).stream().collect(Collectors.groupingBy(SectionCompletion::getStudentId));
        var checks = documents.checklist(organizationId, studentIds).stream().collect(Collectors.groupingBy(Row::studentId));
        var custom = new CustomRequirements(customValues.requirements(organizationId, studentIds));
        var result = new HashMap<Long, Map<StudentSection, Progress>>();
        for (var id : studentIds) {
            var sections = new EnumMap<StudentSection, Progress>(StudentSection.class);
            for (var row : rows.getOrDefault(id, List.of())) {
                var section = StudentSection.valueOf(row.getSection());
                sections.put(section, new Progress(row.getPercent(), row.getMissingItems() == null ? List.of() : row.getMissingItems().lines().toList()));
            }
            sections.put(DOCUMENTS, documentScore(checks.getOrDefault(id, List.of())));
            custom.include(id, sections);
            result.put(id, sections);
        }
        return result;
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
