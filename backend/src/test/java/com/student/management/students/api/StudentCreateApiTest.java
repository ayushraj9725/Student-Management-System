package com.student.management.students.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class StudentCreateApiTest extends StudentApiTestBase {

    @Test
    void registrarAddsAStudentWithEmptySectionsAndOnePrimaryParent(CapturedOutput output) throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        postJson(registrar, base, studentBody("Aarav", "Sharma", "2016-05-12", "98765 43210", cls, "A-100", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentCode", matchesPattern("STU-\\d{6}")))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.fullName").value("Aarav Sharma"))
                .andExpect(jsonPath("$.standardName").value("Class 5"))
                .andExpect(jsonPath("$.completionPercent").value(43))
                .andExpect(jsonPath("$.readyForRegistration").value(false))
                .andExpect(jsonPath("$.version").value(1));

        Long id = jdbc.queryForObject("SELECT id FROM sd_student WHERE organization_id = ?", Long.class, schoolA.id());
        for (String table : new String[]{"sd_personal", "sd_address", "sd_emergency_contact", "sd_previous_institution", "sd_health"}) {
            assertEquals(1, count("SELECT COUNT(*) FROM " + table + " WHERE student_id = ? AND organization_id = ?", id, schoolA.id()), table);
        }
        assertEquals("9876543210", jdbc.queryForObject("SELECT mobile FROM sd_parent WHERE student_id = ? AND is_primary = TRUE", String.class, id));
        assertEquals(1, count("SELECT COUNT(*) FROM sd_student_status_history WHERE student_id = ? AND to_status = 'ACTIVE'", id));
        assertEquals(String.format("STU-%06d", id), jdbc.queryForObject("SELECT student_code FROM sd_student WHERE id = ?", String.class, id));

        getJson(registrar, base + "/" + id).andExpect(status().isOk()).andExpect(jsonPath("$.admissionNumber").value("A-100"));
        assertTrue(output.getOut().contains("operation=student_create outcome=success organizationId=" + schoolA.id()));
        for (String personal : new String[]{"Aarav", "Sharma", "9876543210", "2016-05-12", "Rajesh"}) {
            assertFalse(output.getOut().contains(personal), "log must not contain personal data: " + personal);
        }
    }

    @Test
    void studentIdsAreUniqueAndAdmissionNumbersAreUniquePerSchool() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        Long clsB = standardId(registrarB, schoolB.slug(), "Class 5");
        Long first = createStudent(registrar, schoolA.slug(), studentBody("Aarav", "Sharma", "2016-05-12", "9000000001", cls, "A-1", null));
        Long second = createStudent(registrar, schoolA.slug(), studentBody("Diya", "Verma", "2015-01-02", "9000000002", cls, "A-2", null));
        assertTrue(!first.equals(second));
        postJson(registrar, base, studentBody("Ishaan", "Rao", "2014-03-03", "9000000003", cls, "A-1", null))
                .andExpect(status().isConflict());
        postJson(registrarB, "/api/v1/" + schoolB.slug() + "/students",
                studentBody("Ishaan", "Rao", "2014-03-03", "9000000003", clsB, "A-1", null))
                .andExpect(status().isCreated());
        assertEquals(3, count("SELECT COUNT(DISTINCT student_code) FROM sd_student"));
    }

    @Test
    void invalidInputIsRefusedWithClearErrors() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        postJson(registrar, base, studentBody("Aarav", null, "2016-05-12", "9876543210", cls, null, null))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("Last name")));
        postJson(registrar, base, studentBody("Aarav", "Sharma", "2999-01-01", "9876543210", cls, null, null))
                .andExpect(status().isBadRequest());
        postJson(registrar, base, studentBody("Aarav", "Sharma", "2016-05-12", "12", cls, null, null))
                .andExpect(status().isBadRequest());
        postJson(registrar, base, studentBody("Aar4v", "Sharma", "2016-05-12", "9876543210", cls, null, null))
                .andExpect(status().isBadRequest());
        postJson(registrar, base, studentBody("Aarav", "Sharma", "2016-05-12", "9876543210", 999999L, null, null))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("class or course")));
        postJson(registrar, base, "{}").andExpect(status().isBadRequest());
        assertEquals(0, count("SELECT COUNT(*) FROM sd_student WHERE organization_id = ?", schoolA.id()));
    }

    @Test
    void singleNameStudentNeedsNoLastName() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        String body = studentBody("Lakshmi", null, "2016-05-12", "9876543210", cls, null, null).replace("\"lastName\":null", "\"lastName\":null,\"singleName\":true");
        postJson(registrar, base, body).andExpect(status().isCreated()).andExpect(jsonPath("$.fullName").value("Lakshmi"));
    }

    @Test
    void possibleDuplicateNeedsAReasonAndIsRecorded() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        Long existing = createStudent(registrar, schoolA.slug(), studentBody("Aarav", "Sharma", "2016-05-12", "9876543210", cls, null, null));
        String again = studentBody("AARAV", "Sharma", "2016-05-12", "98765-43210", cls, null, null);
        postJson(registrar, base + "/duplicate-check", "{\"firstName\":\"aarav\",\"dateOfBirth\":\"2016-05-12\",\"parentMobile\":\"9876543210\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(existing.intValue())).andExpect(jsonPath("$[0].standardName").value("Class 5"));
        postJson(registrar, base, again).andExpect(status().isConflict()).andExpect(jsonPath("$.message", containsString("STU-")));
        postJson(registrar, base, studentBody("AARAV", "Sharma", "2016-05-12", "98765-43210", cls, null, "Twin brother"))
                .andExpect(status().isCreated());
        assertEquals(1, count("SELECT COUNT(*) FROM sd_duplicate_override WHERE matched_student_id = ? AND reason = 'Twin brother'", existing));
        postJson(registrar, base + "/duplicate-check", "{\"firstName\":\"Aarav\",\"dateOfBirth\":\"2016-05-13\",\"parentMobile\":\"9876543210\"}")
                .andExpect(jsonPath("$.length()").value(0));
        postJson(registrarB, "/api/v1/" + schoolB.slug() + "/students/duplicate-check",
                "{\"firstName\":\"Aarav\",\"dateOfBirth\":\"2016-05-12\",\"parentMobile\":\"9876543210\"}")
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void onlyAllowedPeopleOfTheRightSchoolCanAdd() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        String body = studentBody("Aarav", "Sharma", "2016-05-12", "9876543210", cls, null, null);
        postJson(viewer, base, body).andExpect(status().isForbidden());
        postJson(plain, base, body).andExpect(status().isForbidden());
        postJson(manager, base, body).andExpect(status().isForbidden());
        postJson(registrarB, base, body).andExpect(status().isNotFound());
        postJson(registrarNoApp, "/api/v1/" + noStudentApp.slug() + "/students", body).andExpect(status().isForbidden());
        mvc_noToken(base, body);
        assertEquals(0, count("SELECT COUNT(*) FROM sd_student"));
    }

    private void mvc_noToken(String url, String body) throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is4xxClientError());
    }
}