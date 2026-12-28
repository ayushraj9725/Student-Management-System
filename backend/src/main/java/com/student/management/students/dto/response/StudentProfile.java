package com.student.management.students.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.student.management.students.enums.ParentRelationship;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

public final class StudentProfile {
    private StudentProfile() {}

    @Builder
    public record Section(Long version, String section, String label, boolean canUpdate, Data data,
                          List<FieldResponse.Answer> customFields) {}

    public sealed interface Data permits Personal, Address, Family, Previous, Health, ExtraFields {}

    @Builder
    public record ExtraFields() implements Data {}

    @Builder
    public record Health(Boolean emergencyTreatmentConsent, String hospitalDoctorName, String hospitalDoctorPhone,
                         String allergies, String chronicConditions, String medication, String vaccinationNote,
                         String visionHearingSpeech, String disabilityType, String disabilityPercent,
                         String disabilityCertificateDetails, String supportPlan, String dietaryRestrictions,
                         String insuranceProvider, String insurancePolicyNumber,
                         @JsonInclude(JsonInclude.Include.NON_NULL) String counsellingNote, boolean medicalAlert) implements Data {}

    @Builder
    public record Measurement(Long id, LocalDate measuredOn, BigDecimal heightCm, BigDecimal weightKg) {}

    @Builder
    public record Personal(String firstName, String middleName, String lastName, boolean singleName,
                           LocalDate dateOfBirth, String gender, String fullName, String dobInWords,
                           String nameAsPerGovtId, String nickname, String nameLocalScript, String nationalityCode,
                           String motherTongueCode, String placeOfBirth, String religion, String socialCategory,
                           Boolean categoryBenefitClaimed, String minorityStatus, String bloodGroup, String identificationMarks, String specialNeeds,
                           String specialNeedsType, String birthCertificateNumber, String governmentId, String pen,
                           String apaar, String studentMobile, String studentEmail, Long photoDocumentId) implements Data {}

    @Builder
    public record Address(String currentLine1, String currentLine2, String currentCity, String currentDistrict,
                          String currentState, String currentPinCode, String currentCountry, boolean permanentSameAsCurrent,
                          String permanentLine1, String permanentLine2, String permanentCity, String permanentDistrict,
                          String permanentState, String permanentPinCode, String permanentCountry, String residenceType,
                          String urbanRural, BigDecimal mapLatitude, BigDecimal mapLongitude, String alternateContactNumber,
                          String familyEmail, String primaryContactMobile) implements Data {}

    @Builder
    public record Family(List<Contact> parents, List<Pickup> pickupPersons, Emergency emergencyContact) implements Data {}
    @Builder
    public record Contact(ParentRelationship relationship, String fullName, String mobile, String email,
                          boolean primary, boolean feePayer, String qualification, String occupation,
                          String organisationDesignation, String annualIncome, String governmentId, String addressText,
                          boolean canPickup, @JsonInclude(JsonInclude.Include.NON_NULL) String custodyNote,
                          String preferredLanguage, String preferredChannel) {}
    @Builder
    public record Pickup(Long id, String name, String relation, String phone) {}
    @Builder
    public record Emergency(String name, String relation, String phone) {}

    @Builder
    public record Previous(Boolean firstTimeAdmission, String institutionName, String boardOrUniversity,
                           String lastClassCompleted, String lastYearAttended, String tcNumber, LocalDate tcDate,
                           String addressCity, String mediumOfInstruction, String lastResult, String reasonForLeaving,
                           String languagesStudied, String registrationNumber, BigDecimal entranceScore,
                           String achievements, String coCurricularInterests, String learningSupportNote) implements Data {}

    @Builder
    public record Change(String section, String fieldCode, String oldValue, String newValue, String reason,
                         Long changedBy, ZonedDateTime changedAt) {}

    @Builder
    public record Sibling(Long id, String studentCode, String fullName, Long standardId, String status) {}

    @Builder
    public record Progress(int percent, List<String> missingItems) {}

    @Builder
    public record Completion(int completionPercent, boolean readyForRegistration,
                             Map<String, Progress> sections, List<String> missingItems) {}
}
