package com.student.management.students.validation;

import com.student.management.students.dto.response.StudentProfile.Progress;
import com.student.management.students.security.StudentSection;
import com.student.management.students.entity.*;
import com.student.management.students.repository.StudentDocumentTypeRepository.Check;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.student.management.students.security.StudentSection.*;

public final class ProfileRequirements {
    private static final Map<StudentSection, Integer> WEIGHTS = Map.of(
            PERSONAL, 30, ADDRESS, 10, PARENTS, 25, PREVIOUS, 10, DOCUMENTS, 15);
    private static final int TOTAL_WEIGHT = WEIGHTS.values().stream().mapToInt(Integer::intValue).sum();

    public static boolean hasRequiredSections(Map<StudentSection, Progress> sections) {
        return sections.keySet().containsAll(WEIGHTS.keySet());
    }

    /** Rounding must never mark an incomplete profile as ready. */
    public static Progress overall(Map<StudentSection, Progress> sections) {
        int weighted = WEIGHTS.entrySet().stream().mapToInt(e -> e.getValue() * sections.get(e.getKey()).percent()).sum();
        var missing = sections.entrySet().stream().filter(e -> e.getKey() != HEALTH)
                .flatMap(e -> e.getValue().missingItems().stream()).toList();
        return new Progress(missing.isEmpty() ? 100 : Math.min(99, Math.round((float) weighted / TOTAL_WEIGHT)), missing);
    }

    private ProfileRequirements() {}
    private int total;
    private final List<String> missing = new ArrayList<>();

    private void require(String label, Object value) {
        total++;
        if (value == null || value instanceof String text && text.isBlank()) missing.add(label);
    }

    private Progress progress() {
        int percent = total == 0 ? 100 : (int) Math.round(100.0 * (total - missing.size()) / total);
        return new Progress(missing.isEmpty() ? 100 : Math.min(percent, 99), List.copyOf(missing));
    }

    public static Progress personal(Student s, PersonalDetails details) {
        var r = new ProfileRequirements();
        r.require("First name", s.getFirstName());
        if (!s.isSingleName()) r.require("Last name", s.getLastName());
        r.require("Date of birth", s.getDateOfBirth());
        r.require("Gender", s.getGender());
        r.require("Nationality", details.getNationalityCode());
        return r.progress();
    }

    public static Progress address(AddressDetails a) {
        var r = new ProfileRequirements();
        r.location("Current", a.getCurrentLine1(), a.getCurrentCity(), a.getCurrentDistrict(), a.getCurrentState(),
                a.getCurrentPinCode(), a.getCurrentCountry());
        if (!a.isPermanentSameAsCurrent()) {
            r.location("Permanent", a.getPermanentLine1(), a.getPermanentCity(), a.getPermanentDistrict(),
                    a.getPermanentState(), a.getPermanentPinCode(), a.getPermanentCountry());
        }
        return r.progress();
    }

    private void location(String prefix, String line, String city, String district, String state, String pin, String country) {
        require(prefix + " address line 1", line);
        require(prefix + " city", city);
        if ("India".equalsIgnoreCase(country) || "IN".equalsIgnoreCase(country) || "IND".equalsIgnoreCase(country)) {
            require(prefix + " district", district);
        }
        require(prefix + " state", state);
        require(prefix + " PIN code", pin);
        require(prefix + " country", country);
    }

    public static Progress parents(List<ParentDetails> parents, EmergencyContact contact) {
        var r = new ProfileRequirements();
        var primary = parents.stream().filter(ParentDetails::isPrimary).toList();
        var responsible = primary.size() == 1 ? primary.getFirst() : null;
        r.require("Contact relationship", responsible == null ? null : responsible.getRelationship());
        r.require("Contact name", responsible == null ? null : responsible.getFullName());
        r.require("Primary contact", responsible);
        r.require("Primary contact mobile", responsible == null ? null : responsible.getMobile());
        r.require("Emergency contact name", contact.getName());
        r.require("Emergency contact relation", contact.getRelation());
        r.require("Emergency contact phone", contact.getPhone());
        return r.progress();
    }

    public static Progress previous(PreviousInstitution p, boolean afterFirstLevel) {
        var r = new ProfileRequirements();
        r.require("First-time admission", p.getFirstTimeAdmission());
        if (Boolean.FALSE.equals(p.getFirstTimeAdmission())) {
            r.require("Previous institution name", p.getInstitutionName());
            r.require("Board or university", p.getBoardOrUniversity());
            r.require("Last class or course completed", p.getLastClassCompleted());
            r.require("Last year attended", p.getLastYearAttended());
            if (afterFirstLevel) {
                r.require("Transfer certificate number", p.getTcNumber());
                r.require("Transfer certificate date", p.getTcDate());
            }
        }
        return r.progress();
    }

    public static Progress health(HealthDetails h, PersonalDetails details) {
        return health(details.getSpecialNeeds(), h.getEmergencyTreatmentConsent(), h.getDisabilityType(),
                h.getDisabilityPercent(), h.getDisabilityCertificateDetails());
    }

    public static Progress health(String specialNeeds, Boolean consent, String type, String percent, String certificate) {
        var r = new ProfileRequirements();
        r.require("Emergency medical treatment consent", consent);
        if (Boolean.TRUE.equals(consent) && "Y".equals(specialNeeds)) {
            r.require("Disability type", type);
            r.require("Disability percentage", percent);
            r.require("Disability certificate details", certificate);
        }
        return r.progress();
    }

    public static Progress documents(List<Check> checklist) {
        var r = new ProfileRequirements();
        for (var item : checklist) {
            if (!"M".equals(item.requirement())) continue;
            String status = item.status() == null ? "pending" : item.status().toLowerCase(Locale.ROOT);
            r.require(item.name() + ": " + status, "verified".equals(status) ? status : null);
        }
        return r.progress();
    }
}
