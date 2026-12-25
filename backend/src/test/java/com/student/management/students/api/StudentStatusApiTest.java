package com.student.management.students.api;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudentStatusApiTest extends StudentApiTestBase {

    private Long student() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        return createStudent(registrar, schoolA.slug(), studentBody("Aarav", "Sharma", "2016-05-12", "9000000001", cls, "A-1", null));
    }

    private static String change(String status, String reason, long version) {
        return "{\"status\":\"" + status + "\"" + (reason == null ? "" : ",\"reason\":\"" + reason + "\"") + ",\"version\":" + version + "}";
    }

    @Test
    void leavingNeedsAReasonSetsTheExitDateAndIsRecorded() throws Exception {
        Long id = student();
        postJson(registrar, base + "/" + id + "/status", change("TC_ISSUED", null, 1))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("reason")));
        postJson(registrar, base + "/" + id + "/status", change("TC_ISSUED", "Moved to another city", 1))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("TC_ISSUED"))
                .andExpect(jsonPath("$.exitDate").isNotEmpty()).andExpect(jsonPath("$.version").value(2));
        assertNotNull(jdbc.queryForObject("SELECT exit_date FROM sd_student WHERE id = ?", java.sql.Date.class, id));
        assertEquals(2, count("SELECT COUNT(*) FROM sd_student_status_history WHERE student_id = ?", id));
        assertEquals("Moved to another city", jdbc.queryForObject(
                "SELECT reason FROM sd_student_status_history WHERE student_id = ? AND to_status = 'TC_ISSUED'", String.class, id));
    }

    @Test
    void finalStatusesCannotBeChangedAndOddMovesAreRefused() throws Exception {
        Long id = student();
        postJson(registrar, base + "/" + id + "/status", change("PASSED_OUT", "Completed Class 12", 1)).andExpect(status().isOk());
        postJson(registrar, base + "/" + id + "/status", change("ACTIVE", null, 2)).andExpect(status().isBadRequest());
        Long other = student2();
        postJson(registrar, base + "/" + other + "/status", change("APPLICANT", null, 1)).andExpect(status().isBadRequest());
        postJson(registrar, base + "/" + other + "/status", change("ACTIVE", null, 1)).andExpect(status().isBadRequest());
    }

    private Long student2() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 6");
        return createStudent(registrar, schoolA.slug(), studentBody("Diya", "Verma", "2014-03-03", "9000000002", cls, "A-2", null));
    }

    @Test
    void makingInactiveNeedsTheDeletePermissionAndCanBeUndone() throws Exception {
        Long id = student();
        postJson(registrar, base + "/" + id + "/status", change("INACTIVE", "Long absence", 1)).andExpect(status().isForbidden());
        postJson(deleter, base + "/" + id + "/status", change("INACTIVE", "Long absence", 1))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"));
        postJson(deleter, base + "/" + id + "/status", change("ACTIVE", null, 2)).andExpect(status().isForbidden());
        postJson(registrar, base + "/" + id + "/status", change("ACTIVE", null, 2))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE")).andExpect(jsonPath("$.exitDate").doesNotExist());
        assertNull(jdbc.queryForObject("SELECT exit_date FROM sd_student WHERE id = ?", java.sql.Date.class, id));
        assertEquals(3, count("SELECT COUNT(*) FROM sd_student_status_history WHERE student_id = ?", id));
    }

    @Test
    void aStaleVersionIsRefusedAndNothingChanges() throws Exception {
        Long id = student();
        postJson(registrar, base + "/" + id + "/status", change("WITHDRAWN", "Left", 0)).andExpect(status().isConflict());
        assertEquals("ACTIVE", jdbc.queryForObject("SELECT status FROM sd_student WHERE id = ?", String.class, id));
        assertEquals(1, count("SELECT COUNT(*) FROM sd_student_status_history WHERE student_id = ?", id));
    }

    @Test
    void permissionsAreChecked() throws Exception {
        Long id = student();
        postJson(viewer, base + "/" + id + "/status", change("WITHDRAWN", "x", 1)).andExpect(status().isForbidden());
        postJson(plain, base + "/" + id + "/status", change("WITHDRAWN", "x", 1)).andExpect(status().isForbidden());
        postJson(registrar, base + "/" + id + "/status", "{\"version\":1}").andExpect(status().isBadRequest());
        postJson(registrar, base + "/" + id + "/status", change("NOPE", "x", 1)).andExpect(status().isBadRequest());
    }
}