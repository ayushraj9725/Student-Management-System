package com.student.management.students.api;

import ch.qos.logback.classic.Level;
import com.student.management.shared.LogCapture;
import com.student.management.students.service.impl.StudentProfileServiceImpl;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StudentHealthApiTest extends StudentApiTestBase {
    @Autowired StudentDirectoryApi directory;
    private Long id;
    private String student;
    private String health;
    private String measurements;

    @BeforeEach
    void setupHealth() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        id = createStudent(registrar, schoolA.slug(), studentBody("Aarav", "Sharma", "2016-05-12", "9876543210", cls, null, null));
        student = base + "/" + id;
        health = student + "/sections/health";
        measurements = health + "/measurements";
        var users = schoolA.activeWithEmail();
        access.grant(schoolA, users.get(3), "student:health:update");
        access.grant(schoolA, users.get(2), "student:health:read");
        access.grant(schoolA, users.get(1), "student:health:update", "student:health:counselling");
    }

    private ResultActions save(int version, String fields) throws Exception {
        return putJson(plain, health, "{\"version\":" + version + ",\"data\":{" + fields + "}}");
    }

    @Test
    void accessRequiresHealthAndTheRightTenantAndApplication() throws Exception {
        String edit = "{\"version\":1,\"data\":{\"emergencyTreatmentConsent\":true}}";
        getJson(registrar, health).andExpect(status().isForbidden());
        getJson(registrar, measurements).andExpect(status().isForbidden());
        putJson(registrar, health, edit).andExpect(status().isForbidden());
        getJson(viewer, health).andExpect(status().isOk()).andExpect(jsonPath("$.canUpdate").value(false));
        putJson(viewer, health, edit).andExpect(status().isForbidden());
        getJson(plain, health).andExpect(status().isOk()).andExpect(jsonPath("$.canUpdate").value(true));
        access.grant(schoolB, schoolB.activeWithEmail().getFirst(), "student:health:update");
        String other = health.replace(schoolA.slug(), schoolB.slug());
        getJson(registrarB, other).andExpect(status().isNotFound());
        getJson(registrarB, other + "/measurements").andExpect(status().isNotFound());
        putJson(registrarB, other, edit).andExpect(status().isNotFound());
        access.grant(noStudentApp, noStudentApp.activeWithEmail().getFirst(), "student:health:update");
        getJson(registrarNoApp, health.replace(schoolA.slug(), noStudentApp.slug())).andExpect(status().isForbidden());
        jdbc.update("UPDATE organizations SET status='SUSPENDED' WHERE id=?", schoolA.id());
        getJson(plain, health).andExpect(status().isOk()).andExpect(jsonPath("$.canUpdate").value(false));
        save(1, "\"emergencyTreatmentConsent\":true").andExpect(status().isForbidden());
    }

    @Test
    void consentAndConditionalRequirementsRespectFalseZeroAndNull() throws Exception {
        save(1, "\"medication\":\"sample\"").andExpect(status().isBadRequest());
        save(1, "\"emergencyTreatmentConsent\":false").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emergencyTreatmentConsent").value(false));
        getJson(plain, student + "/completion").andExpect(jsonPath("$.sections.health.percent").value(100))
                .andExpect(jsonPath("$.completionPercent").value(43));
        save(2, "\"measurement\":{\"measuredOn\":\"2024-01-01\",\"heightCm\":120}").andExpect(status().isBadRequest());
        putJson(registrar, student + "/sections/personal", "{\"version\":2,\"data\":{\"specialNeeds\":\"Y\"}}")
                .andExpect(status().isOk());
        getJson(viewer, student + "/completion").andExpect(jsonPath("$.sections.health.percent").value(100))
                .andExpect(jsonPath("$.sections.health.missingItems", empty()));
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.sections.health").doesNotExist());
        assertFalse(directory.findRegistrationState(schoolA.id(), id).orElseThrow().missingItems().toString().contains("Disability"));
        save(3, "\"emergencyTreatmentConsent\":true,\"disabilityType\":\"sample\",\"disabilityPercent\":\"0\","
                + "\"disabilityCertificateDetails\":\"sample\"").andExpect(status().isOk());
        getJson(plain, student + "/completion").andExpect(jsonPath("$.sections.health.percent").value(100));
        save(4, "\"emergencyTreatmentConsent\":null").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.disabilityPercent").value("********"));
        getJson(plain, student + "/completion").andExpect(jsonPath("$.sections.health.percent").value(0))
                .andExpect(jsonPath("$.sections.health.missingItems", contains("Emergency medical treatment consent")))
                .andExpect(jsonPath("$.missingItems", not(hasItem("Emergency medical treatment consent"))));
        save(5, "\"disabilityType\":null").andExpect(status().isOk());
        save(6, "\"disabilityType\":\"new\"").andExpect(status().isBadRequest());
    }

    @Test
    void directoryGetsOnlyTheAlertAndClearsItAfterTheLastTrigger() throws Exception {
        save(1, "\"emergencyTreatmentConsent\":true,\"allergies\":\"Peanuts\"").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.allergies").value("********")).andExpect(jsonPath("$.data.medicalAlert").value(true));
        getJson(registrar, student).andExpect(jsonPath("$.medicalAlert").value(true))
                .andExpect(content().string(not(containsString("Peanuts"))));
        var summary = directory.findSummary(schoolA.id(), id).orElseThrow();
        assertTrue(summary.medicalAlert());
        assertEquals(List.of("id", "studentCode", "fullName", "status", "standardId", "medicalAlert"),
                Arrays.stream(StudentSummary.class.getRecordComponents()).map(c -> c.getName()).toList());
        assertTrue(directory.findSummary(schoolB.id(), id).isEmpty());
        save(2, "\"allergies\":\"********\"").andExpect(jsonPath("$.version").value(2));
        save(2, "\"allergies\":\"********fake\"").andExpect(status().isBadRequest());
        save(2, "\"chronicConditions\":\"Asthma\"").andExpect(status().isOk());
        save(3, "\"allergies\":null").andExpect(jsonPath("$.data.medicalAlert").value(true));
        save(4, "\"chronicConditions\":\"  \"").andExpect(jsonPath("$.data.medicalAlert").value(false));
        assertFalse(directory.findSummary(schoolA.id(), id).orElseThrow().medicalAlert());
        getJson(registrar, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
        getJson(viewer, student + "/history").andExpect(jsonPath("$.content[0].oldValue").value("********"))
                .andExpect(content().string(not(containsString("Asthma"))));
    }

    @Test
    void counsellingIsSeparatelyProtectedIncludingHistoryCountsAndReasons() throws Exception {
        String body = """
                {"version":1,"reason":"Private reason","data":{"emergencyTreatmentConsent":true,"counsellingNote":"Private note"}}
                """;
        putJson(plain, health, body).andExpect(status().isForbidden());
        putJson(manager, health, body).andExpect(status().isOk()).andExpect(jsonPath("$.data.counsellingNote").value("********"));
        getJson(viewer, health).andExpect(jsonPath("$.data.counsellingNote").doesNotHaveJsonPath());
        save(2, "\"counsellingNote\":null").andExpect(status().isForbidden());
        getJson(viewer, student + "/history?size=1").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].fieldCode").value("health.emergencyTreatmentConsent"))
                .andExpect(jsonPath("$.content[0].reason").value("********"));
        getJson(manager, student + "/history").andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].fieldCode").value("health.counsellingNote"))
                .andExpect(content().string(not(containsString("Private"))));
    }

    @Test
    void allMedicalTextIsMaskedOnWriteAndRead() throws Exception {
        String body = """
                {"version":1,"data":{"emergencyTreatmentConsent":true,"hospitalDoctorName":"Private",
                  "hospitalDoctorPhone":"9876543210","allergies":"Private","chronicConditions":"Private",
                  "medication":"Private","vaccinationNote":"Private","visionHearingSpeech":"Private",
                  "disabilityType":"Private","disabilityPercent":"100","disabilityCertificateDetails":"Private",
                  "supportPlan":"Private","dietaryRestrictions":"Private","insuranceProvider":"Private",
                  "insurancePolicyNumber":"Private","counsellingNote":"Private"}}
                """;
        for (var result : List.of(putJson(manager, health, body), getJson(manager, health))) {
            result.andExpect(status().isOk()).andExpect(jsonPath("$.section").value("health"))
                    .andExpect(jsonPath("$.label").value("Health")).andExpect(jsonPath("$.version").value(2));
            for (var field : List.of("hospitalDoctorName", "hospitalDoctorPhone", "allergies", "chronicConditions",
                    "medication", "vaccinationNote", "visionHearingSpeech", "disabilityType", "disabilityPercent",
                    "disabilityCertificateDetails", "supportPlan", "dietaryRestrictions", "insuranceProvider",
                    "insurancePolicyNumber", "counsellingNote")) {
                result.andExpect(jsonPath("$.data." + field).value("********"));
            }
        }
    }

    @Test
    void rejectsInvalidInputAndRollsBackTheAppendOnLateFailure() throws Exception {
        for (String field : List.of("\"medicalAlert\":true", "\"hospitalDoctorPhone\":\"abc\"", "\"disabilityPercent\":\"100.1\"",
                "\"disabilityPercent\":\"-1\"", "\"measurement\":null", "\"measurement\":{\"heightCm\":110}")) {
            save(1, "\"emergencyTreatmentConsent\":true," + field).andExpect(status().isBadRequest());
        }
        save(1, "\"emergencyTreatmentConsent\":1").andExpect(status().isBadRequest());
        for (String data : List.of("\"measuredOn\":\"2016-05-11\"", "\"measuredOn\":\"2999-01-01\"")) {
            save(1, "\"emergencyTreatmentConsent\":true,\"measurement\":{" + data + ",\"heightCm\":10}").andExpect(status().isBadRequest());
        }
        for (String value : List.of("null", "0", "-1", "20.01", "10000", "\"34\"")) {
            save(1, "\"emergencyTreatmentConsent\":true,\"measurement\":{\"measuredOn\":\"2024-01-01\",\"weightKg\":" + value + "}")
                    .andExpect(status().isBadRequest());
        }
        try (var logs = new LogCapture(StudentProfileServiceImpl.class)) {
            putJson(plain, health, """
                    {"version":1,"reason":"bad\\u0000reason","data":{"emergencyTreatmentConsent":true,
                      "allergies":"Peanuts","measurement":{"measuredOn":"2025-01-02","heightCm":130.5}}}
                    """).andExpect(status().isBadRequest());
            assertTrue(logs.messages(Level.INFO).isEmpty());
            assertTrue(logs.messages(Level.WARN).stream().anyMatch(m -> m.contains("reason=invalid_reason")));
            assertFalse(logs.messages(Level.WARN).toString().contains("Peanuts"));
        }
        getJson(plain, health).andExpect(jsonPath("$.version").value(1)).andExpect(jsonPath("$.data.medicalAlert").value(false));
        getJson(plain, student + "/completion").andExpect(jsonPath("$.sections.health.percent").value(0));
        getJson(plain, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
        getJson(plain, measurements).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void datedMeasurementsAreAppendOnlyOrderedAndBounded(@Autowired EntityManagerFactory factory) throws Exception {
        save(1, "\"emergencyTreatmentConsent\":true,\"measurement\":{\"measuredOn\":\"2025-04-10\",\"heightCm\":138.5,\"weightKg\":34}")
                .andExpect(status().isOk());
        save(2, "\"measurement\":{\"measuredOn\":\"2024-01-01\",\"heightCm\":120}").andExpect(jsonPath("$.version").value(3));
        save(3, "\"measurement\":{\"measuredOn\":\"2025-04-10\",\"weightKg\":35.5}").andExpect(jsonPath("$.version").value(4));
        getJson(viewer, measurements).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.size").value(20)).andExpect(jsonPath("$.content[0].weightKg").value(35.5))
                .andExpect(jsonPath("$.content[1].heightCm").value(138.5)).andExpect(jsonPath("$.content[1].weightKg").value(34.0))
                .andExpect(jsonPath("$.content[2].measuredOn").value("2024-01-01"));
        getJson(viewer, measurements + "?page=1&size=2").andExpect(jsonPath("$.content[0].heightCm").value(120.0));
        for (String query : List.of("?size=101", "?size=0", "?page=-1")) {
            getJson(viewer, measurements + query).andExpect(status().isBadRequest());
        }
        getJson(viewer, student + "/history").andExpect(jsonPath("$.totalElements").value(8))
                .andExpect(jsonPath("$.content[*].newValue", everyItem(is("********"))));
        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        boolean enabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            long before = stats.getPrepareStatementCount();
            getJson(viewer, measurements + "?size=1").andExpect(status().isOk());
            long single = stats.getPrepareStatementCount() - before;
            before = stats.getPrepareStatementCount();
            getJson(viewer, measurements + "?size=3").andExpect(status().isOk());
            assertTrue(single > 0);
            assertEquals(single, stats.getPrepareStatementCount() - before);
        } finally {
            stats.setStatisticsEnabled(enabled);
        }
    }

    @Test
    void racingAppendsWithOneVersionOnlyInsertOnce() throws Exception {
        var start = new CyclicBarrier(2);
        Callable<Integer> append = () -> {
            start.await(10, TimeUnit.SECONDS);
            return save(1, "\"emergencyTreatmentConsent\":true,\"measurement\":{\"measuredOn\":\"2024-01-01\",\"weightKg\":30}")
                    .andReturn().getResponse().getStatus();
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(append);
            var second = pool.submit(append);
            assertEquals(List.of(200, 409), List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS))
                    .stream().sorted().toList());
        }
        getJson(plain, measurements).andExpect(jsonPath("$.totalElements").value(1));
        getJson(plain, student + "/history").andExpect(jsonPath("$.totalElements").value(3));
    }
}
