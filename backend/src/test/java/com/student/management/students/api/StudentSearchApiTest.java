package com.student.management.students.api;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudentSearchApiTest extends StudentApiTestBase {

    private Long cls5;
    private Long cls6;

    private org.springframework.test.web.servlet.ResultActions search(String q) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(base)
                .header("Authorization", registrar).param("q", q));
    }

    private void seed() throws Exception {
        cls5 = standardId(registrar, schoolA.slug(), "Class 5");
        cls6 = standardId(registrar, schoolA.slug(), "Class 6");
        createStudent(registrar, schoolA.slug(), studentBody("Aarav", "Sharma", "2016-05-12", "9000000001", cls5, "A-1", null));
        createStudent(registrar, schoolA.slug(), studentBody("Anaya", "Shah", "2015-02-02", "9000000002", cls5, "A-2", null));
        createStudent(registrar, schoolA.slug(), studentBody("Diya", "Verma", "2014-03-03", "9000000003", cls6, "A-3", null));
        Long clsB = standardId(registrarB, schoolB.slug(), "Class 5");
        createStudent(registrarB, schoolB.slug(), studentBody("Aarav", "Shankar", "2016-05-12", "9000000001", clsB, "A-1", null));
    }

    @Test
    void nameStartsWithIsCaseInsensitiveAndSortedByName() throws Exception {
        seed();
        getJson(registrar, base + "?q=sha").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].lastName").value("Shah"))
                .andExpect(jsonPath("$.content[1].lastName").value("Sharma"));
        getJson(registrar, base + "?q=Aarav").andExpect(jsonPath("$.totalElements").value(1));
        getJson(registrar, base + "?q=arav").andExpect(jsonPath("$.totalElements").value(0));
        search("%").andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void exactStudentIdAdmissionNumberAndParentMobileFindTheStudent() throws Exception {
        seed();
        String code = jdbc.queryForObject("SELECT student_code FROM sd_student WHERE organization_id = ? AND admission_number = 'A-3'", String.class, schoolA.id());
        getJson(registrar, base + "?q=" + code).andExpect(jsonPath("$.content[0].lastName").value("Verma"));
        getJson(registrar, base + "?q=A-2").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].lastName").value("Shah"));
        search("900 000-0001").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].lastName").value("Sharma"));
        getJson(registrar, base + "?q=90000000").andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void filtersAndPagingWork() throws Exception {
        seed();
        getJson(registrar, base + "?standardId=" + cls6).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].standardName").value("Class 6"));
        getJson(registrar, base + "?status=ACTIVE").andExpect(jsonPath("$.totalElements").value(3));
        getJson(registrar, base + "?status=WITHDRAWN").andExpect(jsonPath("$.totalElements").value(0));
        getJson(registrar, base + "?size=2&page=1").andExpect(jsonPath("$.content.length()").value(1)).andExpect(jsonPath("$.totalPages").value(2));
        getJson(registrar, base + "?size=101").andExpect(status().isBadRequest());
        getJson(registrar, base + "?status=NOPE").andExpect(status().isBadRequest());
    }

    @Test
    void aSchoolNeverSeesAnotherSchoolsStudents() throws Exception {
        seed();
        getJson(registrarB, "/api/v1/" + schoolB.slug() + "/students").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].lastName").value("Shankar"));
        Long idOfA = jdbc.queryForObject("SELECT id FROM sd_student WHERE organization_id = ? AND admission_number = 'A-1'", Long.class, schoolA.id());
        getJson(registrarB, "/api/v1/" + schoolB.slug() + "/students/" + idOfA).andExpect(status().isNotFound());
        getJson(registrarB, base).andExpect(status().isNotFound());
        postJson(registrarB, "/api/v1/" + schoolB.slug() + "/students/" + idOfA + "/status",
                "{\"status\":\"INACTIVE\",\"reason\":\"x\",\"version\":1}").andExpect(status().isNotFound());
    }

    @Test
    void anyStudentPermissionOpensTheListButNoPermissionDoesNot() throws Exception {
        seed();
        getJson(viewer, base).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3));
        getJson(manager, base).andExpect(status().isOk());
        getJson(plain, base).andExpect(status().isForbidden());
        getJson(registrarNoApp, "/api/v1/" + noStudentApp.slug() + "/students").andExpect(status().isForbidden());
        Long id = jdbc.queryForObject("SELECT id FROM sd_student WHERE organization_id = ? AND admission_number = 'A-1'", Long.class, schoolA.id());
        getJson(viewer, base + "/" + id).andExpect(status().isOk()).andExpect(jsonPath("$.studentCode").exists());
        getJson(plain, base + "/" + id).andExpect(status().isForbidden());
        getJson(registrar, base + "/999999").andExpect(status().isNotFound());
    }

    @Test
    void pseudonymisedStudentsAreInvisible() throws Exception {
        seed();
        Long id = jdbc.queryForObject("SELECT id FROM sd_student WHERE organization_id = ? AND admission_number = 'A-1'", Long.class, schoolA.id());
        jdbc.update("UPDATE sd_student SET pseudonymised_at = CURRENT_TIMESTAMP WHERE id = ?", id);
        getJson(registrar, base).andExpect(jsonPath("$.totalElements").value(2));
        getJson(registrar, base + "/" + id).andExpect(status().isNotFound());
        assertEquals(0, count("SELECT COUNT(*) FROM sd_student WHERE id = ? AND pseudonymised_at IS NULL", id));
    }
}