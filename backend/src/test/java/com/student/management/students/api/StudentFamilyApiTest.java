package com.student.management.students.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StudentFamilyApiTest extends StudentApiTestBase {
    private String student;
    private String parents;

    @BeforeEach
    void create() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        student = base + "/" + createStudent(registrar, schoolA.slug(), studentBody("Aarav", "Sharma", "2016-05-12", "9876543210", cls, null, null));
        parents = student + "/sections/parents";
    }

    @Test
    void changesPrimaryFeePayerAndEmergencyAndManagesPickupPeople() throws Exception {
        putJson(registrar, parents, """
                {"version":1,"data":{
                  "parents":[{"relationship":"FATHER","primary":false,"feePayer":true,"annualIncome":"450000"},
                             {"relationship":"MOTHER","fullName":"Riya","primary":true,"mobile":"99887 76655","canPickup":true}],
                  "emergencyContact":{"name":"Sita","relation":"Aunt","phone":"90000-00000"},
                  "pickupPersons":[{"name":"Sita","relation":"Aunt","phone":"9000000000"}]}}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        String body = getJson(viewer, parents).andExpect(status().isOk()).andExpect(jsonPath("$.data.parents", hasSize(2)))
                .andExpect(jsonPath("$.data.parents[0].feePayer").value(true))
                .andExpect(jsonPath("$.data.parents[0].annualIncome").value("********"))
                .andExpect(jsonPath("$.data.parents[1].primary").value(true))
                .andExpect(jsonPath("$.data.parents[1].canPickup").value(true))
                .andExpect(jsonPath("$.data.emergencyContact.phone").value("9000000000"))
                .andExpect(jsonPath("$.data.pickupPersons[0].name").value("Sita"))
                .andReturn().getResponse().getContentAsString();
        getJson(registrar, student + "/sections/address").andExpect(jsonPath("$.data.primaryContactMobile").value("9988776655"));
        Number pickup = JsonPath.read(body, "$.data.pickupPersons[0].id");
        putJson(registrar, parents, """
                {"version":2,"data":{"pickupPersons":[{"id":%d,"phone":"9111111111"}]}}
                """.formatted(pickup)).andExpect(status().isOk()).andExpect(jsonPath("$.data.pickupPersons[0].name").value("Sita"));
        getJson(viewer, parents).andExpect(jsonPath("$.data.pickupPersons[0].phone").value("9111111111"));
        putJson(registrar, parents, """
                {"version":3,"data":{"parents":[{"relationship":"MOTHER"}],"pickupPersons":[]}}
                """).andExpect(status().isOk());
        getJson(viewer, parents).andExpect(jsonPath("$.data.parents", hasSize(1)))
                .andExpect(jsonPath("$.data.pickupPersons").isEmpty()).andExpect(jsonPath("$.data.emergencyContact.name").value("Sita"));
        getJson(viewer, student + "/history?size=100").andExpect(jsonPath("$.content[*].oldValue", hasItem("9111111111")))
                .andExpect(content().string(not(containsString("450000"))));
    }

    @Test
    void relativesCanRegisterWithoutParentsButSharedContactsAreNotSiblingEvidence() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        String body = studentBody("Rani", "Sharma", "2016-05-12", "9876543210", cls, null, null)
                .replace("FATHER", "SISTER");
        String rani = base + "/" + createStudent(registrar, schoolA.slug(), body);
        postJson(registrar, base, body).andExpect(status().isConflict());
        getJson(viewer, rani + "/siblings").andExpect(jsonPath("$.totalElements").value(0));
        getJson(viewer, student + "/siblings").andExpect(jsonPath("$.totalElements").value(0));
        getJson(viewer, rani + "/completion").andExpect(jsonPath("$.sections.parents.percent").value(57));
        putJson(registrar, rani + "/sections/parents", """
                {"version":1,"data":{"parents":[{"relationship":"SISTER","feePayer":true},
                {"relationship":"BROTHER","fullName":"Amar","canPickup":true},
                {"relationship":"LEGAL_GUARDIAN","fullName":"Geeta"}]}}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.data.parents", hasSize(3)))
                .andExpect(jsonPath("$.data.parents[0].canPickup").value(true))
                .andExpect(jsonPath("$.data.parents[1].canPickup").value(false))
                .andExpect(jsonPath("$.data.parents[2].primary").value(true))
                .andExpect(jsonPath("$.data.parents[2].feePayer").value(true));
        postJson(registrar, base, body.replace("9876543210", "--------")).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvalidParentListsAndRollsBackInvalidPickupChanges() throws Exception {
        for (String list : List.of("[]", "[{},{},{}]", "[{\"relationship\":\"GUARDIAN\"}]",
                "[{\"relationship\":\"FATHER\",\"primary\":false}]", "[{\"relationship\":\"FATHER\",\"mobile\":null}]",
                "[{\"relationship\":\"FATHER\"},{\"relationship\":\"FATHER\"}]",
                "[{\"relationship\":\"FATHER\"},{\"relationship\":\"MOTHER\",\"fullName\":\"Uma\",\"primary\":true,\"mobile\":\"9876543210\"}]")) {
            putJson(registrar, parents, "{\"version\":1,\"data\":{\"parents\":" + list + "}}")
                    .andExpect(status().isBadRequest());
        }
        putJson(registrar, parents, """
                {"version":1,"data":{"pickupPersons":[{"name":"Uma"},{"id":-1}]}}
                """).andExpect(status().isBadRequest());
        getJson(viewer, parents).andExpect(jsonPath("$.data.pickupPersons").isEmpty())
                .andExpect(jsonPath("$.data.parents[0].primary").value(true));
        getJson(viewer, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void restrictsCustodyNoteOnReadWriteHistoryAndRemoval() throws Exception {
        access.grant(schoolA, schoolA.activeWithEmail().get(1), "rbac:manage", "student:parents:update");
        String note = """
                {"version":1,"data":{"parents":[{"relationship":"FATHER","custodyNote":"private"}]}}
                """;
        putJson(registrar, parents, note).andExpect(status().isForbidden());
        putJson(manager, parents, note).andExpect(status().isOk()).andExpect(jsonPath("$.data.parents[0].custodyNote").value("********"));
        getJson(registrar, parents).andExpect(jsonPath("$.data.parents[0].custodyNote").doesNotExist());
        getJson(registrar, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
        getJson(manager, student + "/history").andExpect(jsonPath("$.content[0].newValue").value("********"));
        putJson(registrar, parents, """
                {"version":2,"data":{"parents":[{"relationship":"MOTHER","primary":true,"fullName":"Uma","mobile":"9000000000"}]}}
                """).andExpect(status().isForbidden());
    }
}
