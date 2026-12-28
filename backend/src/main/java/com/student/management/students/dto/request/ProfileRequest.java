package com.student.management.students.dto.request;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.student.management.students.enums.ParentRelationship;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class ProfileRequest {
    private ProfileRequest() {}

    public interface StrictInput {
        @JsonAnySetter
        default void unknown(String key, Object value) {
            throw new IllegalArgumentException("Unknown or read-only profile field.");
        }
    }

    @Builder
    public record Edit<T extends Data>(@NotNull Long version, @Size(max = 500) String reason,
                                       @NotNull T data, Patch<Map<String, Object>> customValues) implements StrictInput {}

    public sealed interface Data extends StrictInput permits Personal, Address, Family, Previous, Health, Documents, Custom {}

    @Builder
    public record Documents() implements Data {}

    @Builder
    public record Custom() implements Data {}

    @Builder
    public record Health(
            Patch<Boolean> emergencyTreatmentConsent, Patch<String> hospitalDoctorName, Patch<String> hospitalDoctorPhone,
            Patch<String> allergies, Patch<String> chronicConditions, Patch<String> medication, Patch<String> vaccinationNote,
            Patch<String> visionHearingSpeech, Patch<String> disabilityType, Patch<String> disabilityPercent,
            Patch<String> disabilityCertificateDetails, Patch<String> supportPlan, Patch<String> dietaryRestrictions,
            Patch<String> insuranceProvider, Patch<String> insurancePolicyNumber, Patch<String> counsellingNote,
            Patch<Measurement> measurement) implements Data {}

    @Builder
    public record Measurement(Patch<LocalDate> measuredOn, Patch<BigDecimal> heightCm,
                              Patch<BigDecimal> weightKg) implements StrictInput {}

    @Builder
    public record Personal(
            Patch<String> firstName, Patch<String> middleName, Patch<String> lastName, Patch<Boolean> singleName,
            Patch<LocalDate> dateOfBirth, Patch<String> gender, Patch<String> nameAsPerGovtId, Patch<String> nickname,
            Patch<String> nameLocalScript, Patch<String> nationalityCode, Patch<String> motherTongueCode,
            Patch<String> placeOfBirth, Patch<String> religion, Patch<String> socialCategory, Patch<String> minorityStatus,
            Patch<Boolean> categoryBenefitClaimed, Patch<String> bloodGroup, Patch<String> identificationMarks, Patch<String> specialNeeds,
            Patch<String> specialNeedsType, Patch<String> birthCertificateNumber, Patch<String> governmentId,
            Patch<Boolean> governmentIdConsent, Patch<String> pen, Patch<String> apaar,
            Patch<String> studentMobile, Patch<String> studentEmail) implements Data {}

    @Builder
    public record Address(
            Patch<String> currentLine1, Patch<String> currentLine2, Patch<String> currentCity, Patch<String> currentDistrict,
            Patch<String> currentState, Patch<String> currentPinCode, Patch<String> currentCountry,
            Patch<Boolean> permanentSameAsCurrent, Patch<String> permanentLine1, Patch<String> permanentLine2,
            Patch<String> permanentCity, Patch<String> permanentDistrict, Patch<String> permanentState,
            Patch<String> permanentPinCode, Patch<String> permanentCountry, Patch<String> residenceType,
            Patch<String> urbanRural, Patch<BigDecimal> mapLatitude, Patch<BigDecimal> mapLongitude,
            Patch<String> alternateContactNumber, Patch<String> familyEmail) implements Data {}

    @Builder
    public record Family(Patch<List<Contact>> parents, Patch<List<Pickup>> pickupPersons,
                         Patch<Emergency> emergencyContact) implements Data {}

    @Builder
    public record Contact(
            Patch<ParentRelationship> relationship, Patch<String> fullName, Patch<String> mobile, Patch<String> email,
            Patch<Boolean> primary, Patch<Boolean> feePayer, Patch<String> qualification, Patch<String> occupation,
            Patch<String> organisationDesignation, Patch<String> annualIncome, Patch<String> governmentId,
            Patch<String> addressText, Patch<Boolean> canPickup, Patch<String> custodyNote,
            Patch<String> preferredLanguage, Patch<String> preferredChannel) implements StrictInput {}

    @Builder
    public record Emergency(Patch<String> name, Patch<String> relation, Patch<String> phone) implements StrictInput {}
    @Builder
    public record Pickup(Patch<Long> id, Patch<String> name, Patch<String> relation, Patch<String> phone) implements StrictInput {}

    @Builder
    public record Previous(
            Patch<Boolean> firstTimeAdmission, Patch<String> institutionName, Patch<String> boardOrUniversity,
            Patch<String> lastClassCompleted, Patch<String> lastYearAttended, Patch<String> tcNumber, Patch<LocalDate> tcDate,
            Patch<String> addressCity, Patch<String> mediumOfInstruction, Patch<String> lastResult,
            Patch<String> reasonForLeaving, Patch<String> languagesStudied, Patch<String> registrationNumber,
            Patch<String> achievements, Patch<String> coCurricularInterests, Patch<String> learningSupportNote) implements Data {}
}
