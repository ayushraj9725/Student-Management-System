package com.student.management.students.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StudentCompletionApiTest extends StudentApiTestBase {
    @Autowired StudentDirectoryApi directory;
    private Long id;
    private String student;

    @BeforeEach
    void create() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        id = createStudent(registrar, schoolA.slug(), studentBody("Aarav", "Sharma", "2016-05-12", "9876543210", cls, null, null));
        student = base + "/" + id;
    }

    private void save(String section, int version, String data) throws Exception {
        putJson(registrar, student + "/sections/" + section, "{\"version\":" + version + ",\"data\":" + data + "}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(version + 1));
    }

    @Test
    void calculatesWeightedProgressAndOnlyShowsAllowedMissingItems() throws Exception {
        getJson(registrar, student + "/completion").andExpect(status().isOk()).andExpect(jsonPath("$.completionPercent").value(38))
                .andExpect(jsonPath("$.sections.personal.percent").value(80)).andExpect(jsonPath("$.sections.health").doesNotExist())
                .andExpect(jsonPath("$.missingItems", hasItems("Nationality", "Photo: pending", "Birth certificate: pending")))
                .andExpect(jsonPath("$.missingItems", not(hasItem("Emergency medical treatment consent"))));
        save("personal", 1, "{\"nationalityCode\":\"IN\"}");
        getJson(registrar, student).andExpect(jsonPath("$.completionPercent").value(44));
        save("address", 2, """
                {"currentLine1":"Near park","currentCity":"Patna","currentState":"Bihar","currentPinCode":"800001","currentCountry":"India"}
                """);
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.sections.address.percent").value(83))
                .andExpect(jsonPath("$.sections.address.missingItems", contains("Current district")));
        save("address", 3, "{\"currentDistrict\":\"Patna\"}");
        getJson(registrar, student + "/sections/address").andExpect(jsonPath("$.data.currentCity").value("Patna"))
                .andExpect(jsonPath("$.data.currentDistrict").value("Patna"));
        save("parents", 4, "{\"emergencyContact\":{\"name\":\"Sita\",\"relation\":\"Aunt\",\"phone\":\"9000000000\"}}");
        save("previous-institution", 5, "{\"firstTimeAdmission\":true}");
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.completionPercent").value(75))
                .andExpect(jsonPath("$.readyForRegistration").value(false)).andExpect(jsonPath("$.missingItems", hasSize(2)));
        var admission = directory.findRegistrationState(schoolA.id(), id).orElseThrow();
        assertEquals(75, admission.completionPercent());
        assertTrue(admission.missingItems().contains("Health section incomplete"));
        assertTrue(directory.findRegistrationState(schoolB.id(), id).isEmpty());
        assertEquals(7, count("SELECT COUNT(*) FROM sd_completion WHERE student_id=?", id));
        assertEquals(75, count("SELECT percent FROM sd_completion WHERE student_id=? AND section='OVERALL'", id));

        jdbc.update("UPDATE sd_health SET emergency_treatment_consent=FALSE WHERE student_id=?", id);
        jdbc.update("""
                INSERT INTO sd_document_type(organization_id,name,requirement,active,sensitive,sort_order,created_at)
                VALUES (?, 'Photo','M',TRUE,FALSE,1,CURRENT_TIMESTAMP)
                """, schoolA.id());
        jdbc.update("""
                INSERT INTO sd_student_document(organization_id,student_id,document_type_id,status,created_at)
                SELECT organization_id,?,id,'UPLOADED',CURRENT_TIMESTAMP FROM sd_document_type WHERE organization_id=?
                """, id, schoolA.id());
        save("personal", 6, "{\"nickname\":\"Sunny\"}");
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.completionPercent").value(85))
                .andExpect(jsonPath("$.missingItems", contains("Photo: uploaded"))).andExpect(jsonPath("$.readyForRegistration").value(false));
        jdbc.update("UPDATE sd_student_document SET status='VERIFIED' WHERE student_id=?", id);
        save("personal", 7, "{\"nickname\":null}");
        getJson(registrar, student).andExpect(jsonPath("$.completionPercent").value(100)).andExpect(jsonPath("$.readyForRegistration").value(true));
        assertTrue(directory.findRegistrationState(schoolA.id(), id).orElseThrow().readyForRegistration());
        save("address", 8, "{\"permanentSameAsCurrent\":false}");
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.readyForRegistration").value(false))
                .andExpect(jsonPath("$.missingItems", hasItem("Permanent city")));
    }

    @Test
    void previousSchoolAllowsStagedEntryAndRequiresTransferDetailsAtHigherLevels() throws Exception {
        save("previous-institution", 1, """
                {"firstTimeAdmission":false,"institutionName":"Central School","boardOrUniversity":"State",
                 "lastClassCompleted":"Class 4","lastYearAttended":"2025","learningSupportNote":"private"}
                """);
        getJson(registrar, student + "/sections/previous-institution").andExpect(jsonPath("$.label").value("Previous school"))
                .andExpect(jsonPath("$.data.institutionName").value("Central School"))
                .andExpect(jsonPath("$.data.learningSupportNote").value("********"));
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.sections['previous-institution'].percent").value(71))
                .andExpect(jsonPath("$.missingItems", hasItems("Transfer certificate number", "Transfer certificate date")));
        save("previous-institution", 2, "{\"tcNumber\":\"TC-10\",\"tcDate\":\"2025-03-15\"}");
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.sections['previous-institution'].percent").value(100));
        jdbc.update("UPDATE organizations SET institution_type='COLLEGE' WHERE id=?", schoolA.id());
        getJson(registrar, student + "/sections/previous-institution").andExpect(jsonPath("$.label").value("Previous college"));
    }
}
