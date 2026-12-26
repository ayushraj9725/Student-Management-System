package com.student.management.students.api;

import com.jayway.jsonpath.JsonPath;
import ch.qos.logback.classic.Level;
import com.student.management.shared.LogCapture;
import com.student.management.students.service.impl.StudentProfileServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StudentProfileApiTest extends StudentApiTestBase {
    @Autowired StudentDirectoryApi directory;
    private Long id;
    private String student;

    @BeforeEach
    void addStudent() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        id = createStudent(registrar, schoolA.slug(), studentBody("Aarav", "Sharma", "2016-05-12", "9876543210", cls, null, null));
        student = base + "/" + id;
    }

    private ResultActions save(String section, long version, String data) throws Exception {
        return putJson(registrar, student + "/sections/" + section, "{\"version\":" + version + ",\"data\":" + data + "}");
    }

    @Test
    void typedPartialEditsKeepZeroFalseAndOmittedFieldsAndRejectWrongShapes() throws Exception {
        save("address", 1, """
                {"mapLatitude":0,"mapLongitude":-10.25,"permanentSameAsCurrent":false,"currentLine1":"First"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        save("address", 2, "{\"currentLine1\":null}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentLine1").doesNotExist()).andExpect(jsonPath("$.data.mapLatitude").value(0.0))
                .andExpect(jsonPath("$.data.mapLongitude").value(-10.25)).andExpect(jsonPath("$.data.permanentSameAsCurrent").value(false));
        save("address", 3, "{}").andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3));
        for (String invalid : List.of("{\"currentCity\":5}", "{\"mapLatitude\":\"12\"}", "{\"permanentSameAsCurrent\":null}",
                "{\"mapLongitude\":1.1234567}", "{\"primaryContactMobile\":null}")) {
            save("address", 3, invalid).andExpect(status().isBadRequest());
        }
        for (String invalid : List.of("{\"parents\":null}", "{\"parents\":[null]}", "{\"pickupPersons\":[{\"id\":1.5}]}",
                "{\"parents\":[{\"relationship\":\"FATHER\",\"admin\":true}]}", "{\"emergencyContact\":false}")) {
            save("parents", 3, invalid).andExpect(status().isBadRequest());
        }
        getJson(registrar, student).andExpect(jsonPath("$.version").value(3));
    }

    @Test
    void logsCommittedChangesAndSpecificRejectionsWithoutContactValues() throws Exception {
        try (var logs = new LogCapture(StudentProfileServiceImpl.class)) {
            save("parents", 1, """
                    {"parents":[{"relationship":"FATHER"},{"relationship":"BROTHER","fullName":"PrivateName",
                    "primary":true,"mobile":"9999999999"}]}
                    """).andExpect(status().isBadRequest());
            assertTrue(logs.messages(Level.INFO).isEmpty());
            save("personal", 1, "{\"nickname\":\"PrivateName\"}").andExpect(status().isOk());
            save("personal", 1, "{}").andExpect(status().isConflict());
            getJson(viewer, student + "/sections/address").andExpect(status().isForbidden());
            getJson(viewer, student + "/siblings").andExpect(status().isOk());
            assertEquals(1, logs.messages(Level.INFO).size());
            assertTrue(logs.messages(Level.INFO).getFirst().contains("section=PERSONAL changes=1"));
            for (String reason : List.of("multiple_primary_contacts", "stale_version", "missing_permission")) {
                assertTrue(logs.messages(Level.WARN).stream().anyMatch(m -> m.contains("reason=" + reason)));
            }
            assertTrue(logs.messages(Level.DEBUG).stream().anyMatch(m -> m.contains("operation=student_siblings")));
            assertTrue(logs.list.stream().noneMatch(e -> e.getFormattedMessage().matches(".*(PrivateName|9999999999).*")));
        }
    }

    @Test
    void suspendedSchoolReadsButCannotEdit() throws Exception {
        jdbc.update("UPDATE organizations SET status='SUSPENDED' WHERE id=?", schoolA.id());
        getJson(registrar, student + "/sections/address").andExpect(status().isOk()).andExpect(jsonPath("$.canUpdate").value(false));
        getJson(registrar, base + "/settings/standards").andExpect(status().isOk());
        save("address", 1, "{\"currentCity\":\"Patna\"}").andExpect(status().isForbidden());
        getJson(registrar, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
        jdbc.update("UPDATE organizations SET status='ACTIVE' WHERE id=?", schoolA.id());
        getJson(registrar, student + "/sections/address").andExpect(status().isOk()).andExpect(jsonPath("$.canUpdate").value(true));
    }

    @Test
    void identityNeedsAReasonAndHistoryKeepsEachOldAndNewValue() throws Exception {
        for (String field : List.of("\"firstName\":\"Arun\"", "\"lastName\":\"Roy\"", "\"middleName\":\"Dev\"",
                "\"dateOfBirth\":\"2016-05-21\"", "\"gender\":\"OTHER\"")) {
            save("personal", 1, "{" + field + "}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("reason")));
        }
        getJson(registrar, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
        putJson(registrar, student + "/sections/personal", """
                {"version":1,"reason":" Certificate correction ","data":{"firstName":"Arun","dateOfBirth":"2016-05-21","gender":"OTHER"}}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        getJson(registrar, student + "/sections/personal").andExpect(jsonPath("$.data.fullName").value("Arun Sharma"))
                .andExpect(jsonPath("$.data.dobInWords").value("Twenty-first May two thousand sixteen"));
        getJson(registrar, student).andExpect(jsonPath("$.fullName").value("Arun Sharma"));
        getJson(registrar, student + "/history?size=1").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].fieldCode").value("personal.gender"))
                .andExpect(jsonPath("$.content[0].oldValue").value("MALE")).andExpect(jsonPath("$.content[0].newValue").value("OTHER"))
                .andExpect(jsonPath("$.content[0].changedBy").value(schoolA.activeWithEmail().getFirst().intValue()))
                .andExpect(jsonPath("$.content[0].changedAt").isNotEmpty())
                .andExpect(jsonPath("$.content[0].reason").value("Certificate correction"));
        getJson(viewer, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
        putJson(registrar, student + "/sections/personal", """
                {"version":2,"reason":"Single legal name","data":{"lastName":null,"singleName":true,"nationalityCode":"IN"}}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3))
                .andExpect(jsonPath("$.data.fullName").value("Arun"));
        save("address", 1, "{\"currentCity\":\"Patna\"}").andExpect(status().isConflict());
        getJson(registrar, student + "/sections/address").andExpect(jsonPath("$.data.currentCity").doesNotExist());
    }

    @Test
    void masksValuesRequiresConsentAndDoesNotOverwriteWithMaskOrMissingFields() throws Exception {
        save("personal", 1, "{\"governmentId\":\"123412341234\"}").andExpect(status().isBadRequest());
        save("personal", 1, """
                {"governmentId":"123412341234","governmentIdConsent":true,"nickname":"Sunny","bloodGroup":"AB+"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.data.governmentId").value("********1234"))
                .andExpect(jsonPath("$.data.bloodGroup").value("********"));
        save("personal", 2, "{\"governmentId\":\"********1234\",\"bloodGroup\":\"********\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        save("personal", 2, "{\"nickname\":null}").andExpect(status().isOk());
        getJson(registrar, student + "/sections/personal").andExpect(jsonPath("$.data.nickname").doesNotExist())
                .andExpect(jsonPath("$.data.bloodGroup").value("********"));
        assertEquals("123412341234", jdbc.queryForObject("SELECT government_id FROM sd_personal WHERE student_id=?", String.class, id));
        getJson(registrar, student + "/history").andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(content().string(not(containsString("123412341234")))).andExpect(content().string(not(containsString("AB+"))))
                .andExpect(jsonPath("$.content[*].newValue", hasItem("********1234")));
    }

    @Test
    void refusesUnknownReadOnlyAndInvalidValues() throws Exception {
        for (String data : List.of("{\"firstName\":null}", "{\"lastName\":null}", "{\"dateOfBirth\":\"2999-01-01\"}",
                "{\"gender\":\"invalid\"}", "{\"dateOfBirth\":\"2019-02-29\"}", "{\"singleName\":1}",
                "{\"organizationId\":1}", "{\"studentEmail\":\"invalid\"}", "{\"photoDocumentId\":1}")) {
            save("personal", 1, data).andExpect(status().isBadRequest());
        }
        save("address", 1, "{\"mapLatitude\":91}").andExpect(status().isBadRequest());
        save("previous-institution", 1, "{\"entranceScore\":99}").andExpect(status().isBadRequest());
        save("other", 1, "{}").andExpect(status().isNotFound());
        putJson(registrar, student + "/sections/address", "{\"data\":{}}").andExpect(status().isBadRequest());
        getJson(registrar, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void checksReadWriteAndTenantForEveryRoute() throws Exception {
        String other = "/api/v1/" + schoolB.slug() + "/students/" + id;
        String edit = "{\"version\":1,\"data\":{}}";
        for (String section : List.of("personal", "address", "parents", "previous-institution")) {
            String path = "/sections/" + section;
            getJson(registrarB, other + path).andExpect(status().isNotFound());
            putJson(registrarB, other + path, edit).andExpect(status().isNotFound());
            getJson(plain, student + path).andExpect(status().isForbidden());
            putJson(viewer, student + path, edit).andExpect(status().isForbidden());
            if (!section.equals("parents")) getJson(viewer, student + path).andExpect(status().isForbidden());
        }
        getJson(viewer, student + "/sections/parents").andExpect(status().isOk()).andExpect(jsonPath("$.canUpdate").value(false));
        for (String path : List.of("/history", "/completion", "/siblings")) {
            getJson(registrarB, other + path).andExpect(status().isNotFound());
            getJson(plain, student + path).andExpect(status().isForbidden());
        }
        getJson(manager, student + "/siblings").andExpect(status().isForbidden());
        getJson(viewer, student + "/completion").andExpect(jsonPath("$.sections", aMapWithSize(1)))
                .andExpect(jsonPath("$.sections.parents.percent").value(57)).andExpect(jsonPath("$.missingItems", hasSize(3)));
    }

    @Test
    void siblingsMatchOnAnyParentOnlyInTheSameSchool() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 6");
        Long sibling = createStudent(registrar, schoolA.slug(), studentBody("Diya", "Sharma", "2015-09-12", "9000000000", cls, null, null));
        Long clsB = standardId(registrarB, schoolB.slug(), "Class 6");
        createStudent(registrarB, schoolB.slug(), studentBody("Arun", "Roy", "2014-01-02", "9876543210", clsB, null, null));
        getJson(viewer, student + "/siblings").andExpect(jsonPath("$.totalElements").value(0));
        putJson(registrar, base + "/" + sibling + "/sections/parents", """
                {"version":1,"data":{"parents":[{"relationship":"FATHER"},{"relationship":"MOTHER","fullName":"Sara","mobile":"98765-43210"}]}}
                """).andExpect(status().isOk());
        getJson(viewer, student + "/siblings?size=1").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(sibling.intValue())).andExpect(content().string(not(containsString("9876543210"))));
        assertEquals(id, directory.findSiblings(schoolA.id(), sibling, 0, 20).getFirst().id());
        assertTrue(directory.findSiblings(schoolB.id(), sibling, 0, 20).isEmpty());
        jdbc.update("UPDATE sd_student SET pseudonymised_at=CURRENT_TIMESTAMP WHERE id=?", sibling);
        getJson(viewer, student + "/siblings").andExpect(jsonPath("$.totalElements").value(0));
        assertTrue(directory.findSiblings(schoolA.id(), sibling, 0, 20).isEmpty());
    }
}
