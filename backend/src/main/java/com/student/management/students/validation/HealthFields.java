package com.student.management.students.validation;

import com.student.management.exception.BadRequestException;
import com.student.management.students.dto.request.Patch;
import com.student.management.students.dto.request.ProfileRequest.Health;
import com.student.management.students.entity.HealthDetails;

import java.math.BigDecimal;
import java.util.List;

public final class HealthFields {
    private HealthFields() {}

    /** Refusal or withdrawal can be recorded without erasing previously collected information. */
    public static void merge(HealthDetails h, Health d, List<ProfileFields.Change> changes) {
        var f = new ProfileFields("health", changes);
        f.flag("emergencyTreatmentConsent", d.emergencyTreatmentConsent(), h.getEmergencyTreatmentConsent(), h::setEmergencyTreatmentConsent, true);
        int beforeDetails = changes.size();
        f.text("hospitalDoctorName", d.hospitalDoctorName(), h.getHospitalDoctorName(), h::setHospitalDoctorName, 200);
        f.phone("hospitalDoctorPhone", d.hospitalDoctorPhone(), h.getHospitalDoctorPhone(), h::setHospitalDoctorPhone);
        f.text("allergies", d.allergies(), h.getAllergies(), h::setAllergies, 5000);
        f.text("chronicConditions", d.chronicConditions(), h.getChronicConditions(), h::setChronicConditions, 5000);
        f.text("medication", d.medication(), h.getMedication(), h::setMedication, 5000);
        f.text("vaccinationNote", d.vaccinationNote(), h.getVaccinationNote(), h::setVaccinationNote, 5000);
        f.text("visionHearingSpeech", d.visionHearingSpeech(), h.getVisionHearingSpeech(), h::setVisionHearingSpeech, 5000);
        f.text("disabilityType", d.disabilityType(), h.getDisabilityType(), h::setDisabilityType, 500);
        f.text("disabilityPercent", d.disabilityPercent(), h.getDisabilityPercent(), h::setDisabilityPercent, 20, HealthFields::percent);
        f.text("disabilityCertificateDetails", d.disabilityCertificateDetails(), h.getDisabilityCertificateDetails(), h::setDisabilityCertificateDetails, 5000);
        f.text("supportPlan", d.supportPlan(), h.getSupportPlan(), h::setSupportPlan, 5000);
        f.text("dietaryRestrictions", d.dietaryRestrictions(), h.getDietaryRestrictions(), h::setDietaryRestrictions, 5000);
        f.text("insuranceProvider", d.insuranceProvider(), h.getInsuranceProvider(), h::setInsuranceProvider, 200);
        f.text("insurancePolicyNumber", d.insurancePolicyNumber(), h.getInsurancePolicyNumber(), h::setInsurancePolicyNumber, 100);
        f.text("counsellingNote", d.counsellingNote(), h.getCounsellingNote(), h::setCounsellingNote, 5000);
        if (!Boolean.TRUE.equals(h.getEmergencyTreatmentConsent()) && (d.measurement() != null
                || changes.subList(beforeDetails, changes.size()).stream().anyMatch(c -> c.after() != null))) {
            throw new BadRequestException("Guardian consent is required to record health details.");
        }
    }

    private static String percent(String value) {
        if (!value.matches("[0-9]+(\\.[0-9]+)?") || new BigDecimal(value).compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BadRequestException("Disability percentage must be between 0 and 100.");
        }
        return value;
    }

    public static BigDecimal measurement(Patch<BigDecimal> patch) {
        if (patch == null || patch.value() == null) return null;
        BigDecimal value = patch.value();
        if (value.signum() <= 0 || value.compareTo(BigDecimal.valueOf(9999.9)) > 0 || value.stripTrailingZeros().scale() > 1) {
            throw new BadRequestException("Enter a positive measurement up to 9999.9 with at most one decimal place.");
        }
        return value.setScale(1);
    }
}
