package com.student.management.students.validation;

import com.student.management.students.dto.response.StudentProfile.Progress;
import com.student.management.students.entity.AddressDetails;
import com.student.management.students.entity.HealthDetails;
import com.student.management.students.entity.PersonalDetails;
import com.student.management.students.entity.PreviousInstitution;
import com.student.management.students.repository.StudentDocumentTypeRepository.Check;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.student.management.students.security.StudentSection.*;
import static org.junit.jupiter.api.Assertions.*;

class ProfileRequirementsTest {
    @Test
    void weightsAndRoundingDoNotShowOneHundredWhenSomethingIsMissing() {
        var done = new Progress(100, List.of());
        var empty = new Progress(0, List.of("missing"));
        var partial = new Progress(99, List.of("Photo: pending"));
        assertEquals(61, ProfileRequirements.overall(Map.of(PERSONAL, done, ADDRESS, empty, PARENTS, done,
                PREVIOUS, empty, HEALTH, empty, DOCUMENTS, empty)).percent());
        assertEquals(done, ProfileRequirements.overall(Map.of(PERSONAL, done, ADDRESS, done, PARENTS, done,
                PREVIOUS, done, HEALTH, empty, DOCUMENTS, done)));
        assertEquals(done, ProfileRequirements.overall(Map.of(PERSONAL, done, ADDRESS, done, PARENTS, done,
                PREVIOUS, done, DOCUMENTS, done)));
        assertEquals(99, ProfileRequirements.overall(Map.of(PERSONAL, done, ADDRESS, done, PARENTS, done,
                PREVIOUS, done, HEALTH, done, DOCUMENTS, partial)).percent());
    }

    @Test
    void onlyMandatoryVerifiedDocumentsCount() {
        var progress = ProfileRequirements.documents(List.of(new Check("Photo", "M", "VERIFIED"),
                new Check("Proof", "M", "EXPIRED"), new Check("Other", "O", null), new Check("TC", "C", null)));
        assertEquals(new Progress(50, List.of("Proof: expired")), progress);
        assertEquals(100, ProfileRequirements.documents(List.of(new Check("Other", "O", null))).percent());
    }

    @Test
    void disabilityDetailsOnlyApplyWhenRequestedAndNoIsAnAnswer() {
        var student = new PersonalDetails();
        var health = new HealthDetails();
        assertEquals(0, ProfileRequirements.health(health, student).percent());
        health.setEmergencyTreatmentConsent(false);
        assertEquals(100, ProfileRequirements.health(health, student).percent());
        student.setSpecialNeeds("Y");
        assertEquals(100, ProfileRequirements.health(health, student).percent());
        health.setEmergencyTreatmentConsent(true);
        assertEquals(25, ProfileRequirements.health(health, student).percent());
        health.setDisabilityType("type");
        health.setDisabilityPercent("40");
        health.setDisabilityCertificateDetails("provided");
        assertEquals(100, ProfileRequirements.health(health, student).percent());
    }

    @Test
    void districtAndTransferCertificateAreConditional() {
        var address = new AddressDetails();
        address.setCurrentCountry("US");
        assertFalse(ProfileRequirements.address(address).missingItems().contains("Current district"));
        address.setPermanentSameAsCurrent(false);
        address.setPermanentCountry("IN");
        assertTrue(ProfileRequirements.address(address).missingItems().contains("Permanent district"));
        var previous = new PreviousInstitution();
        previous.setFirstTimeAdmission(false);
        assertEquals(4, ProfileRequirements.previous(previous, false).missingItems().size());
        assertEquals(6, ProfileRequirements.previous(previous, true).missingItems().size());
        previous.setFirstTimeAdmission(true);
        assertEquals(100, ProfileRequirements.previous(previous, true).percent());
    }
}
