package com.student.management.students.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.shared.context.CallerContext;
import com.student.management.students.dto.request.RevealRequest;
import com.student.management.students.dto.response.RevealedField;
import com.student.management.students.entity.HealthDetails;
import com.student.management.students.entity.PersonalDetails;
import com.student.management.students.mapper.ProfileMapper;
import com.student.management.students.repository.*;
import com.student.management.students.security.SectionPermissionPolicy;
import com.student.management.students.security.StudentPermissions;
import com.student.management.students.security.StudentSection;
import com.student.management.students.service.StudentDirectoryService;
import com.student.management.students.service.StudentRevealService;
import com.student.management.students.util.StudentWriteLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

import static com.student.management.students.security.StudentSection.*;
import static java.util.Map.entry;

@Service
@Slf4j
@RequiredArgsConstructor
public class StudentRevealServiceImpl implements StudentRevealService {
    private static final Pattern CONTACT = Pattern.compile("parents\\.([A-Z_]+)\\.(annualIncome|governmentId|custodyNote)");
    private static final Map<String, Function<PersonalDetails, String>> PERSONAL_FIELDS = Map.of(
            "religion", PersonalDetails::getReligion, "socialCategory", PersonalDetails::getSocialCategory,
            "minorityStatus", PersonalDetails::getMinorityStatus, "bloodGroup", PersonalDetails::getBloodGroup,
            "specialNeeds", PersonalDetails::getSpecialNeeds, "specialNeedsType", PersonalDetails::getSpecialNeedsType,
            "governmentId", PersonalDetails::getGovernmentId, "pen", PersonalDetails::getPen, "apaar", PersonalDetails::getApaar);
    private static final Map<String, Function<HealthDetails, String>> HEALTH_FIELDS = Map.ofEntries(
            entry("hospitalDoctorName", HealthDetails::getHospitalDoctorName), entry("hospitalDoctorPhone", HealthDetails::getHospitalDoctorPhone),
            entry("allergies", HealthDetails::getAllergies), entry("chronicConditions", HealthDetails::getChronicConditions),
            entry("medication", HealthDetails::getMedication), entry("vaccinationNote", HealthDetails::getVaccinationNote),
            entry("visionHearingSpeech", HealthDetails::getVisionHearingSpeech), entry("disabilityType", HealthDetails::getDisabilityType),
            entry("disabilityPercent", HealthDetails::getDisabilityPercent), entry("disabilityCertificateDetails", HealthDetails::getDisabilityCertificateDetails),
            entry("supportPlan", HealthDetails::getSupportPlan), entry("dietaryRestrictions", HealthDetails::getDietaryRestrictions),
            entry("insuranceProvider", HealthDetails::getInsuranceProvider), entry("insurancePolicyNumber", HealthDetails::getInsurancePolicyNumber),
            entry("counsellingNote", HealthDetails::getCounsellingNote));

    private final PermissionChecker perm;
    private final StudentDirectoryService directory;
    private final PersonalDetailsRepository personal;
    private final HealthDetailsRepository health;
    private final PreviousInstitutionRepository previous;
    private final ParentDetailsRepository parents;
    private final CustomFieldValueRepository answers;
    private final StudentAccessLogRepository access;
    private final ProfileMapper mapper;

    /** Resolve the section from the field, never from a caller-supplied permission or property path. */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public RevealedField reveal(String slug, Long id, RevealRequest request) {
        var caller = CallerContext.require(slug, true);
        if (!perm.has("student:reveal")) throw denied();
        directory.requireStudent(caller, id);
        Long org = caller.organizationId();
        String code = request.fieldCode();
        var contact = CONTACT.matcher(code);
        StudentSection section;
        String value;
        if (PERSONAL_FIELDS.containsKey(code)) {
            section = check(PERSONAL);
            value = PERSONAL_FIELDS.get(code).apply(personal.findByOrganizationIdAndStudentId(org, id));
        } else if (HEALTH_FIELDS.containsKey(code)) {
            section = check(HEALTH);
            if (code.equals("counsellingNote") && !perm.has(StudentPermissions.COUNSELLING)) throw denied();
            value = HEALTH_FIELDS.get(code).apply(health.findByOrganizationIdAndStudentId(org, id));
        } else if (code.equals("learningSupportNote")) {
            section = check(PREVIOUS);
            value = previous.findByOrganizationIdAndStudentId(org, id).getLearningSupportNote();
        } else if (contact.matches()) {
            section = check(PARENTS);
            if (contact.group(2).equals("custodyNote") && !perm.has("rbac:manage")) throw denied();
            var parent = parents.findAllByOrganizationIdAndStudentIdOrderByRelationship(org, id).stream()
                    .filter(p -> p.getRelationship().equals(contact.group(1))).findFirst().orElseThrow(this::missing);
            value = switch (contact.group(2)) {
                case "annualIncome" -> parent.getAnnualIncome();
                case "governmentId" -> parent.getGovernmentId();
                case "custodyNote" -> parent.getCustodyNote();
                default -> throw missing();
            };
        } else if (code.startsWith("custom.")) {
            var entry = answers.sensitiveEntry(org, id, code.substring(7)).orElseThrow(this::missing);
            section = check(Arrays.stream(values()).filter(s -> s.fieldSection().equals(entry.field().getSection()))
                    .findFirst().orElseThrow(this::missing));
            value = entry.answer() == null ? null : entry.answer().getFieldValue();
        } else {
            throw new BadRequestException("Invalid sensitive field code.");
        }
        if (value == null || value.isBlank()) throw missing();
        access.save(mapper.access(caller, id, "REVEAL", section.code(), code, ZonedDateTime.now()));
        StudentWriteLog.afterCommit(() -> log.info("operation=student_reveal outcome=success organizationId={} userId={} studentId={} section={}",
                org, caller.userId(), id, section));
        return mapper.revealed(code, value);
    }

    private StudentSection check(StudentSection section) {
        if (!SectionPermissionPolicy.canRead(section, SectionPermissionPolicy.heldBy(perm))) throw denied();
        return section;
    }

    private ForbiddenException denied() {
        return new ForbiddenException("You do not have permission to reveal this field.");
    }

    private ResourceNotFoundException missing() {
        return new ResourceNotFoundException("Sensitive value not found.");
    }
}
