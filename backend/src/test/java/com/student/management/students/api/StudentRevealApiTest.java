package com.student.management.students.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StudentRevealApiTest extends StudentApiTestBase {
    private Long id;
    private String student;
    private static final String ID = "{\"fieldCode\":\"governmentId\"}";

    @BeforeEach
    void register() throws Exception {
        var standard = standardId(registrar, schoolA.slug(), "Class 5");
        id = createStudent(registrar, schoolA.slug(), studentBody("Mira", "Rao", "2016-05-12", "9876543210", standard, null, null));
        student = base + "/" + id;
        access.grant(schoolA, schoolA.activeWithEmail().get(1), "student:reveal", "student:read", "student:health:update");
        access.grant(schoolA, schoolA.activeWithEmail().get(2), "student:reveal");
    }

    private int reveals() {
        return count("SELECT COUNT(*) FROM sd_access_log WHERE organization_id=? AND student_id=? AND action='REVEAL'", schoolA.id(), id);
    }

    @Test
    void oneFieldOnlyWithBothPermissionsAndAtomicAudit(@Autowired PlatformTransactionManager tx) throws Exception {
        postJson(manager, base + "/settings/custom-fields", """
                {"code":"stop","label":"Stop","section":"PERSONAL","dataType":"TEXT","required":false,
                 "sensitive":true,"retired":false,"sortOrder":0}
                """).andExpect(status().isCreated());
        putJson(registrar, student + "/sections/personal", """
                {"version":1,"data":{"governmentId":"123412341234","governmentIdConsent":true},"customValues":{"stop":"Hill Road"}}
                """).andExpect(status().isOk());
        String url = student + "/reveal";
        postJson(registrar, url, ID).andExpect(status().isForbidden());
        postJson(viewer, url, ID).andExpect(status().isForbidden());
        postJson(viewer, url, "{\"fieldCode\":\"custom.stop\"}").andExpect(status().isForbidden());
        postJson(manager, url, "{}").andExpect(status().isBadRequest());
        postJson(manager, url, "{\"fieldCode\":\"firstName\"}").andExpect(status().isBadRequest());
        postJson(manager, url, "{\"fieldCode\":\"bloodGroup\"}").andExpect(status().isNotFound());
        access.grant(schoolB, schoolB.activeWithEmail().getFirst(), "student:reveal");
        postJson(registrarB, url.replace(schoolA.slug(), schoolB.slug()), ID).andExpect(status().isNotFound());
        access.grant(noStudentApp, noStudentApp.activeWithEmail().getFirst(), "student:reveal");
        postJson(registrarNoApp, url.replace(schoolA.slug(), noStudentApp.slug()), ID).andExpect(status().isForbidden());
        assertEquals(0, reveals());
        postJson(manager, url, ID).andExpect(status().isOk()).andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.value").value("123412341234")).andExpect(content().string(not(containsString("Hill Road"))));
        postJson(manager, url, "{\"fieldCode\":\"custom.stop\"}").andExpect(status().isOk()).andExpect(jsonPath("$.value").value("Hill Road"));
        getJson(manager, student + "/sections/personal").andExpect(jsonPath("$.data.governmentId").value("********1234"));
        assertEquals(1, count("SELECT COUNT(*) FROM sd_access_log WHERE student_id=? AND section='personal' AND field_code='governmentId'", id));
        new TransactionTemplate(tx).executeWithoutResult(status -> {
            assertDoesNotThrow(() -> { postJson(manager, url, ID).andExpect(status().isOk()); });
            assertEquals(3, reveals());
            status.setRollbackOnly();
        });
        assertEquals(2, reveals());
        jdbc.update("UPDATE organizations SET status='SUSPENDED' WHERE id=?", schoolA.id());
        postJson(manager, url, ID).andExpect(status().isForbidden());
        assertEquals(2, reveals());
    }

    @Test
    void restrictedNotesRequireAdditionalPermissions() throws Exception {
        access.grant(schoolA, schoolA.activeWithEmail().get(3), "student:reveal", "student:health:update",
                "student:health:counselling", "student:parents:update", "rbac:manage");
        putJson(plain, student + "/sections/parents", """
                {"version":1,"data":{"parents":[{"relationship":"FATHER","custodyNote":"private","annualIncome":"450000"}]}}
                """).andExpect(status().isOk());
        putJson(plain, student + "/sections/health", """
                {"version":2,"data":{"emergencyTreatmentConsent":true,"counsellingNote":"restricted","allergies":"Peanuts"}}
                """).andExpect(status().isOk());
        String url = student + "/reveal";
        for (var code : new String[]{"counsellingNote", "parents.FATHER.custodyNote"}) {
            String request = "{\"fieldCode\":\"" + code + "\"}";
            postJson(manager, url, request).andExpect(status().isForbidden());
            postJson(plain, url, request).andExpect(status().isOk()).andExpect(jsonPath("$.fieldCode").value(code));
        }
        postJson(viewer, url, "{\"fieldCode\":\"parents.FATHER.annualIncome\"}").andExpect(jsonPath("$.value").value("450000"));
        postJson(manager, url, "{\"fieldCode\":\"allergies\"}").andExpect(jsonPath("$.value").value("Peanuts"));
        assertEquals(4, reveals());
    }
}
