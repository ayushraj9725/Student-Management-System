package com.student.management.students.mapper;

import com.student.management.shared.context.CallerContext.Caller;
import com.student.management.students.dto.response.FieldResponse.Answer;
import com.student.management.students.dto.response.RevealedField;
import com.student.management.students.dto.response.StudentProfile.*;
import com.student.management.students.entity.*;
import com.student.management.students.security.SensitiveValueMasker;
import com.student.management.students.security.StudentSection;
import com.student.management.students.service.FamilySectionService.Household;
import com.student.management.students.util.BirthDateWords;
import com.student.management.students.validation.ProfileFields;
import org.mapstruct.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

/** Only these fields leave the service. A read never invokes an edit validator or setter. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR,
        imports = {BirthDateWords.class, ProfileFields.class})
public interface ProfileMapper {
    RevealedField revealed(String fieldCode, String value);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "ipAddress", ignore = true)
    StudentAccessLog access(Caller caller, Long studentId, String action, String section, String fieldCode,
                            ZonedDateTime accessedAt);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    PersonalDetails newPersonal(Long organizationId, Long studentId, String dobInWords);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    AddressDetails newAddress(Long organizationId, Long studentId);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EmergencyContact newEmergency(Long organizationId, Long studentId);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    PreviousInstitution newPrevious(Long organizationId, Long studentId);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    HealthDetails newHealth(Long organizationId, Long studentId);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    HealthMeasurement newMeasurement(Long organizationId, Long studentId, LocalDate measuredOn,
                                     BigDecimal heightCm, BigDecimal weightKg);

    Measurement measurement(HealthMeasurement measurement);

    @Mapping(target = "hospitalDoctorName", qualifiedByName = "hidden")
    @Mapping(target = "hospitalDoctorPhone", qualifiedByName = "hidden")
    @Mapping(target = "allergies", qualifiedByName = "hidden")
    @Mapping(target = "chronicConditions", qualifiedByName = "hidden")
    @Mapping(target = "medication", qualifiedByName = "hidden")
    @Mapping(target = "vaccinationNote", qualifiedByName = "hidden")
    @Mapping(target = "visionHearingSpeech", qualifiedByName = "hidden")
    @Mapping(target = "disabilityType", qualifiedByName = "hidden")
    @Mapping(target = "disabilityPercent", qualifiedByName = "hidden")
    @Mapping(target = "disabilityCertificateDetails", qualifiedByName = "hidden")
    @Mapping(target = "supportPlan", qualifiedByName = "hidden")
    @Mapping(target = "dietaryRestrictions", qualifiedByName = "hidden")
    @Mapping(target = "insuranceProvider", qualifiedByName = "hidden")
    @Mapping(target = "insurancePolicyNumber", qualifiedByName = "hidden")
    @Mapping(target = "counsellingNote", expression = "java(counselling ? hidden(details.getCounsellingNote()) : null)")
    Health health(HealthDetails details, boolean medicalAlert, @Context boolean counselling);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    ParentDetails newContact(Long organizationId, Long studentId, String relationship);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    PickupPerson newPickup(Long organizationId, Long studentId, String name);

    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    SectionCompletion newScore(Long organizationId, Long studentId, String section);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "percent", source = "percent")
    @Mapping(target = "missingItems", qualifiedByName = "storedItems")
    void updateScore(@MappingTarget SectionCompletion row, Progress progress);

    @Named("storedItems")
    default String storedItems(List<String> items) {
        return items.isEmpty() ? null : String.join("\n", items);
    }

    @Mapping(target = "completionPercent", source = "total.percent")
    @Mapping(target = "sections", source = "sections")
    @Mapping(target = "readyForRegistration", expression = "java(total.missingItems().isEmpty())")
    @Mapping(target = "missingItems", source = "sections", qualifiedByName = "visibleItems")
    Completion completion(Progress total, Map<String, Progress> sections);

    @Named("visibleItems")
    default List<String> visibleItems(Map<String, Progress> sections) {
        return sections.entrySet().stream().filter(e -> !StudentSection.HEALTH.code().equals(e.getKey()))
                .flatMap(e -> e.getValue().missingItems().stream()).toList();
    }

    Section section(Long version, String section, String label, boolean canUpdate, Data data, List<Answer> customFields);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "changedBy", source = "caller.userId")
    @Mapping(target = "oldValue", source = "change.before")
    @Mapping(target = "newValue", source = "change.after")
    StudentChangeLog history(Caller caller, Long studentId, String section, ProfileFields.Change change,
                             String reason, ZonedDateTime changedAt);

    @Mapping(target = "dobInWords", expression = "java(BirthDateWords.format(student.getDateOfBirth()))")
    @Mapping(target = "religion", source = "details.religion", qualifiedByName = "hidden")
    @Mapping(target = "socialCategory", source = "details.socialCategory", qualifiedByName = "hidden")
    @Mapping(target = "minorityStatus", source = "details.minorityStatus", qualifiedByName = "hidden")
    @Mapping(target = "bloodGroup", source = "details.bloodGroup", qualifiedByName = "hidden")
    @Mapping(target = "specialNeeds", source = "details.specialNeeds", qualifiedByName = "hidden")
    @Mapping(target = "specialNeedsType", source = "details.specialNeedsType", qualifiedByName = "hidden")
    @Mapping(target = "governmentId", source = "details.governmentId", qualifiedByName = "identifier")
    @Mapping(target = "pen", source = "details.pen", qualifiedByName = "identifier")
    @Mapping(target = "apaar", source = "details.apaar", qualifiedByName = "identifier")
    Personal personal(Student student, PersonalDetails details);

    Address address(AddressDetails address, String primaryContactMobile);

    @Mapping(target = "parents", source = "contacts")
    @Mapping(target = "pickupPersons", source = "pickups")
    @Mapping(target = "emergencyContact", source = "emergency")
    Family family(Household household, @Context boolean admin);

    @Mapping(target = "annualIncome", qualifiedByName = "hidden")
    @Mapping(target = "governmentId", qualifiedByName = "identifier")
    @Mapping(target = "custodyNote", expression = "java(admin ? hidden(parent.getCustodyNote()) : null)")
    Contact contact(ParentDetails parent, @Context boolean admin);

    Pickup pickup(PickupPerson person);
    Emergency emergency(EmergencyContact contact);

    @Mapping(target = "learningSupportNote", qualifiedByName = "hidden")
    Previous previous(PreviousInstitution institution);

    @Mapping(target = "oldValue", expression = "java(ProfileFields.mask(row.getFieldCode(), row.getOldValue()))")
    @Mapping(target = "newValue", expression = "java(ProfileFields.mask(row.getFieldCode(), row.getNewValue()))")
    @Mapping(target = "reason", expression = "java(\"health\".equals(row.getSection()) ? hidden(row.getReason()) : row.getReason())")
    Change change(StudentChangeLog row);

    @Named("hidden")
    default String hidden(String value) {
        return SensitiveValueMasker.maskText(value);
    }

    @Named("identifier")
    default String identifier(String value) {
        return SensitiveValueMasker.maskIdentifier(value);
    }
}
