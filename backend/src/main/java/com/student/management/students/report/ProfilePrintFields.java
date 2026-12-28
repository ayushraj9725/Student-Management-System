package com.student.management.students.report;

import com.student.management.students.entity.*;
import com.student.management.students.repository.AddressDetailsRepository.AddressWithContact;
import com.student.management.students.service.FamilySectionService.Household;
import com.student.management.students.util.BirthDateWords;

public final class ProfilePrintFields {
    private ProfilePrintFields() {}

    public static void personal(PrintableProfile out, Student s, PersonalDetails p) {
        out.field("First name", s.getFirstName());
        out.field("Middle name", s.getMiddleName());
        out.field("Last name", s.getLastName());
        out.field("Single name", s.isSingleName());
        out.field("Date of birth", s.getDateOfBirth());
        out.field("In words", BirthDateWords.format(s.getDateOfBirth()));
        out.field("Gender", s.getGender());
        out.field("Name on government ID", p.getNameAsPerGovtId());
        out.field("Local name", p.getNameLocalScript());
        out.field("Nickname", p.getNickname());
        out.field("Nationality", p.getNationalityCode());
        out.field("Mother tongue", p.getMotherTongueCode());
        out.field("Place of birth", p.getPlaceOfBirth());
        out.sensitive("Religion", "religion", p.getReligion());
        out.sensitive("Social category", "socialCategory", p.getSocialCategory());
        out.field("Category benefit claimed", p.getCategoryBenefitClaimed());
        out.sensitive("Minority status", "minorityStatus", p.getMinorityStatus());
        out.field("Identification marks", p.getIdentificationMarks());
        out.sensitive("Special needs", "specialNeeds", p.getSpecialNeeds());
        out.sensitive("Special needs type", "specialNeedsType", p.getSpecialNeedsType());
        out.field("Birth certificate number", p.getBirthCertificateNumber());
        out.sensitive("Government ID", "governmentId", p.getGovernmentId());
        out.sensitive("PEN", "pen", p.getPen());
        out.sensitive("APAAR", "apaar", p.getApaar());
        out.field("Mobile", p.getStudentMobile());
        out.field("Email", p.getStudentEmail());
    }

    public static void address(PrintableProfile out, AddressWithContact row) {
        var a = row.address();
        out.field("Current address", a.getCurrentLine1());
        out.field("Address line 2", a.getCurrentLine2());
        out.field("City", a.getCurrentCity());
        out.field("District", a.getCurrentDistrict());
        out.field("State", a.getCurrentState());
        out.field("PIN code", a.getCurrentPinCode());
        out.field("Country", a.getCurrentCountry());
        out.field("Permanent address same as current", a.isPermanentSameAsCurrent());
        if (!a.isPermanentSameAsCurrent()) {
            out.field("Permanent address", a.getPermanentLine1());
            out.field("Address line 2", a.getPermanentLine2());
            out.field("City", a.getPermanentCity());
            out.field("District", a.getPermanentDistrict());
            out.field("State", a.getPermanentState());
            out.field("PIN code", a.getPermanentPinCode());
            out.field("Country", a.getPermanentCountry());
        }
        out.field("Residence type", a.getResidenceType());
        out.field("Urban or rural", a.getUrbanRural());
        out.field("Latitude", a.getMapLatitude());
        out.field("Longitude", a.getMapLongitude());
        out.field("Primary mobile", row.mobile());
        out.field("Alternate number", a.getAlternateContactNumber());
        out.field("Family email", a.getFamilyEmail());
    }

    public static void family(PrintableProfile out, Household household, boolean admin) {
        for (var p : household.contacts()) {
            String prefix = "contact." + p.getId() + ".";
            out.field("Relationship", p.getRelationship());
            out.field("Full name", p.getFullName());
            out.field("Mobile", p.getMobile());
            out.field("Email", p.getEmail());
            out.field("Primary", p.isPrimary());
            out.field("Fee payer", p.isFeePayer());
            out.field("Qualification", p.getQualification());
            out.field("Occupation", p.getOccupation());
            out.field("Organisation and designation", p.getOrganisationDesignation());
            out.sensitive("Annual income", prefix + "annualIncome", p.getAnnualIncome());
            out.sensitive("Government ID", prefix + "governmentId", p.getGovernmentId());
            out.field("Address", p.getAddressText());
            out.field("Can pick up", p.isCanPickup());
            if (admin) out.sensitive("Custody note", prefix + "custodyNote", p.getCustodyNote());
            out.field("Preferred language", p.getPreferredLanguage());
            out.field("Preferred channel", p.getPreferredChannel());
        }
        for (var p : household.pickups()) {
            out.field("Authorised pickup", p.getName());
            out.field("Relation", p.getRelation());
            out.field("Phone", p.getPhone());
        }
        emergency(out, household.emergency());
    }

    public static void emergency(PrintableProfile out, EmergencyContact e) {
        out.field("Emergency contact", e.getName() == null ? "Not recorded" : e.getName());
        out.field("Relation", e.getRelation());
        out.field("Phone", e.getPhone());
    }

    public static void health(PrintableProfile out, HealthDetails h, boolean counselling) {
        out.sensitive("Emergency treatment consent", "emergencyTreatmentConsent", h.getEmergencyTreatmentConsent());
        out.sensitive("Doctor or hospital", "hospitalDoctorName", h.getHospitalDoctorName());
        out.sensitive("Doctor phone", "hospitalDoctorPhone", h.getHospitalDoctorPhone());
        out.sensitive("Chronic conditions", "chronicConditions", h.getChronicConditions());
        out.sensitive("Medication", "medication", h.getMedication());
        out.sensitive("Vaccination", "vaccinationNote", h.getVaccinationNote());
        out.sensitive("Vision, hearing and speech", "visionHearingSpeech", h.getVisionHearingSpeech());
        out.sensitive("Disability", "disabilityType", h.getDisabilityType());
        out.sensitive("Disability percentage", "disabilityPercent", h.getDisabilityPercent());
        out.sensitive("Disability certificate", "disabilityCertificateDetails", h.getDisabilityCertificateDetails());
        out.sensitive("Support plan", "supportPlan", h.getSupportPlan());
        out.sensitive("Dietary restrictions", "dietaryRestrictions", h.getDietaryRestrictions());
        out.sensitive("Insurance provider", "insuranceProvider", h.getInsuranceProvider());
        out.sensitive("Policy number", "insurancePolicyNumber", h.getInsurancePolicyNumber());
        if (counselling) out.sensitive("Counselling", "counsellingNote", h.getCounsellingNote());
    }

    public static void previous(PrintableProfile out, PreviousInstitution p) {
        out.field("First admission", p.getFirstTimeAdmission());
        out.field("Institution", p.getInstitutionName());
        out.field("Board or university", p.getBoardOrUniversity());
        out.field("Last class", p.getLastClassCompleted());
        out.field("Last year", p.getLastYearAttended());
        out.field("Transfer certificate", p.getTcNumber());
        out.field("Transfer date", p.getTcDate());
        out.field("Address and city", p.getAddressCity());
        out.field("Medium", p.getMediumOfInstruction());
        out.field("Last result", p.getLastResult());
        out.field("Reason for leaving", p.getReasonForLeaving());
        out.field("Languages studied", p.getLanguagesStudied());
        out.field("Registration number", p.getRegistrationNumber());
        out.field("Entrance score", p.getEntranceScore());
        out.field("Achievements", p.getAchievements());
        out.field("Co-curricular interests", p.getCoCurricularInterests());
        out.sensitive("Learning support", "learningSupportNote", p.getLearningSupportNote());
    }
}
