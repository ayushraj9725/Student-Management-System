package com.student.management.students.api;

import com.student.management.students.job.StudentRetentionJob;
import com.student.management.students.service.StudentRetentionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StudentRetentionTest extends StudentApiTestBase {
    @Autowired StudentRetentionJob job;
    @Autowired StudentRetentionService retention;
    @Autowired StudentDirectoryApi directory;
    private final LocalDate cutoff = LocalDate.now().minusYears(3);

    @Test
    void scrubsValuesButKeepsEventsAndBlocksAllViews(@Autowired PlatformTransactionManager tx) throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        Long id = createStudent(registrar, schoolA.slug(), studentBody("Mira", "Rao", "2016-05-12", "9876543210", cls, "A123", null));
        String student = base + "/" + id;
        access.grant(schoolA, schoolA.activeWithEmail().get(1), "student:read", "student:health:update", "student:reveal", "student:export");
        postJson(manager, base + "/settings/custom-fields", """
                {"code":"stop","label":"Stop","section":"PERSONAL","dataType":"TEXT","required":false,
                 "sensitive":true,"retired":false,"sortOrder":0}
                """).andExpect(status().isCreated());
        putJson(registrar, student + "/sections/personal", """
                {"version":1,"data":{"governmentId":"123412341234","governmentIdConsent":true},"customValues":{"stop":"Hill Road"}}
                """).andExpect(status().isOk());
        putJson(manager, student + "/sections/health", """
                {"version":2,"data":{"emergencyTreatmentConsent":true,"allergies":"Peanuts",
                "measurement":{"measuredOn":"2024-01-01","heightCm":120}}}
                """).andExpect(status().isOk());
        String reveal = "{\"fieldCode\":\"governmentId\"}";
        postJson(manager, student + "/reveal", reveal).andExpect(status().isOk());
        postJson(registrar, student + "/status", """
                {"version":3,"status":"WITHDRAWN","reason":"Family moved"}
                """).andExpect(status().isOk());
        jdbc.update("UPDATE sd_student SET exit_date=? WHERE id=?", cutoff.minusDays(1), id);
        int changes = count("SELECT COUNT(*) FROM sd_change_log WHERE student_id=?", id);
        assertTrue(changes > 0);
        new TransactionTemplate(tx).executeWithoutResult(status -> {
            assertEquals(1, retention.pseudonymiseBatch(schoolA.id()));
            assertTrue(directory.findSummary(schoolA.id(), id).isEmpty());
            status.setRollbackOnly();
        });
        assertTrue(directory.findSummary(schoolA.id(), id).isPresent());
        assertEquals(1, count("SELECT COUNT(*) FROM sd_health WHERE student_id=? AND allergies IS NOT NULL", id));
        job.run();
        job.run();
        assertTrue(directory.findSummary(schoolA.id(), id).isEmpty());
        assertTrue(directory.findRegistrationState(schoolA.id(), id).isEmpty());
        for (String path : new String[]{"", "/sections/personal", "/documents", "/history", "/completion", "/preview"}) {
            getJson(manager, student + path).andExpect(status().isNotFound());
        }
        postJson(manager, student + "/reveal", reveal).andExpect(status().isNotFound());
        getJson(registrar, base).andExpect(jsonPath("$.totalElements").value(0));
        getJson(registrar, base + "/completion-report").andExpect(jsonPath("$.totalElements").value(0));
        assertEquals(5, count("SELECT version FROM sd_student WHERE id=? AND pseudonymised_at IS NOT NULL", id));
        assertEquals(1, count("SELECT COUNT(*) FROM sd_student WHERE id=? AND full_name='Removed' AND admission_number IS NULL AND NOT medical_alert", id));
        assertEquals(LocalDate.of(2000, 1, 1), jdbc.queryForObject("SELECT date_of_birth FROM sd_student WHERE id=?", LocalDate.class, id));
        assertEquals(1, count("SELECT COUNT(*) FROM sd_personal WHERE student_id=? AND government_id IS NULL", id));
        assertEquals(1, count("SELECT COUNT(*) FROM sd_custom_field_value WHERE student_id=? AND field_value IS NULL", id));
        assertEquals(1, count("SELECT COUNT(*) FROM sd_health WHERE student_id=? AND allergies IS NULL", id));
        assertEquals(1, count("SELECT COUNT(*) FROM sd_health_measurement WHERE student_id=? AND height_cm IS NULL AND measured_on=DATE '2000-01-01'", id));
        assertEquals(0, count("SELECT COUNT(*) FROM sd_parent WHERE student_id=? AND (mobile IS NOT NULL OR full_name IS NOT NULL)", id));
        assertEquals(1, count("SELECT COUNT(*) FROM sd_access_log WHERE student_id=? AND action='REVEAL'", id));
        assertEquals(0, count("SELECT COUNT(*) FROM sd_student_status_history WHERE student_id=? AND reason IS NOT NULL", id));
        assertEquals(changes, count("SELECT COUNT(*) FROM sd_change_log WHERE student_id=? AND old_value IS NULL AND new_value IS NULL AND reason IS NULL", id));
    }

    @Test
    void tenantAndStrictCalendarBoundaryAcrossBatchesAndConcurrentRuns() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        Long other = standardId(registrarB, schoolB.slug(), "Class 5");
        Long id = createStudent(registrarB, schoolB.slug(), studentBody("Ravi", "Rao", "2016-05-12", "9876543210", other, null, null));
        jdbc.update("UPDATE sd_student SET exit_date=?,status='INACTIVE' WHERE id=?", cutoff.minusDays(1), id);
        jdbc.update("""
                INSERT INTO sd_student(organization_id,student_code,standard_id,first_name,last_name,full_name,single_name,
                  date_of_birth,gender,status,exit_date,completion_percent,ready_for_registration,medical_alert,version,created_at)
                SELECT ?, 'RET-' || x, ?, 'Sample','Rai','Sample Rai',false,DATE '2015-01-01','MALE',
                  CASE WHEN x=1 THEN 'ACTIVE' WHEN x=2 THEN 'APPLICANT' WHEN x=3 THEN 'PASSED_OUT'
                  WHEN x=4 THEN 'WITHDRAWN' ELSE 'TC_ISSUED' END, ?,0,false,false,0,CURRENT_TIMESTAMP FROM SYSTEM_RANGE(1,108)
                """, schoolA.id(), cls, cutoff.minusDays(1));
        jdbc.update("UPDATE sd_student SET exit_date=? WHERE student_code='RET-5'", cutoff);
        jdbc.update("UPDATE sd_student SET exit_date=? WHERE student_code='RET-6'", cutoff.plusDays(1));
        jdbc.update("UPDATE sd_student SET exit_date=NULL WHERE student_code='RET-7'");
        assertEquals(50, retention.pseudonymiseBatch(schoolA.id()));
        assertTrue(directory.findSummary(schoolB.id(), id).isPresent());
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Integer> process = () -> retention.pseudonymiseBatch(schoolA.id());
            var first = pool.submit(process);
            var second = pool.submit(process);
            assertTrue(first.get() + second.get() <= 53);
        }
        job.run();
        assertTrue(directory.findSummary(schoolB.id(), id).isEmpty());
        assertEquals(103, count("SELECT COUNT(*) FROM sd_student WHERE organization_id=? AND version=1 AND pseudonymised_at IS NOT NULL", schoolA.id()));
        getJson(registrar, base).andExpect(jsonPath("$.totalElements").value(5));
        assertEquals(0, retention.pseudonymiseBatch(schoolA.id()));
    }
}
