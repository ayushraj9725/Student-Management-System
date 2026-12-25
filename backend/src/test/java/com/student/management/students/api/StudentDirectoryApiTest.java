package com.student.management.students.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudentDirectoryApiTest extends StudentApiTestBase {
    @Autowired StudentDirectoryApi directory;

    @Test
    void otherModulesGetASmallSummaryOnlyForTheirOwnSchool() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        Long id = createStudent(registrar, schoolA.slug(), studentBody("Aarav", "Sharma", "2016-05-12", "9876543210", cls, null, null));
        StudentSummary summary = directory.findSummary(schoolA.id(), id).orElseThrow();
        assertEquals("Aarav Sharma", summary.fullName());
        assertEquals("ACTIVE", summary.status());
        assertEquals(cls, summary.standardId());
        assertFalse(summary.medicalAlert());
        assertTrue(directory.findSummary(schoolB.id(), id).isEmpty());
        jdbc.update("UPDATE sd_student SET pseudonymised_at = CURRENT_TIMESTAMP WHERE id = ?", id);
        assertTrue(directory.findSummary(schoolA.id(), id).isEmpty());
    }
}