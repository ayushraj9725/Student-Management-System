package com.student.management.students.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class EntryApiTest extends StudentApiTestBase {
    private final String path = "/drafts/" + UUID.randomUUID();

    private String draft(String version, String sections) throws Exception {
        var student = studentBody("Neha", "Rao", "2016-05-12", "9000000001", standardId(registrar, schoolA.slug(), "Class 5"), null, null);
        return "{\"version\":" + version + ",\"student\":" + student + ",\"sections\":" + sections + ",\"step\":\"address\",\"saved\":[\"personal\"]}";
    }

    @Test
    void resumeAndSubmitOnce() throws Exception {
        var url = base + path;
        var input = draft("null", "{\"address\":{\"data\":{\"currentCity\":\"Pune\",\"permanentSameAsCurrent\":false,\"mapLatitude\":0}}}");
        getJson(registrar, base + "/drafts/options").andExpect(status().isOk()).andExpect(jsonPath("$.types").isNotEmpty());
        putJson(registrar, url, input).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(0));
        getJson(registrar, url).andExpect(jsonPath("$.entry.sections.address.data.currentCity").value("Pune"));
        getJson(registrar, base).andExpect(jsonPath("$.totalElements").value(0));
        putJson(registrar, url, input.replace("Pune", "Goa")).andExpect(status().isConflict());
        String confirm = "{\"version\":0}";
        var response = postJson(registrar, url + "/submit", confirm).andExpect(status().isOk()).andReturn().getResponse();
        Number id = JsonPath.read(response.getContentAsString(), "$.id");
        postJson(registrar, url + "/submit", confirm).andExpect(jsonPath("$.id").value(id.intValue()));
        getJson(registrar, base + "/" + id + "/sections/address").andExpect(jsonPath("$.data.currentCity").value("Pune"));
        getJson(registrar, base).andExpect(jsonPath("$.totalElements").value(1));
        getJson(registrar, base + "/drafts").andExpect(jsonPath("$.totalElements").value(0));
        getJson(registrar, url).andExpect(status().isNotFound());
    }

    @Test
    void incompleteDraftCanResumeThenRegisterAllSectionsWithConsent() throws Exception {
        var user = schoolA.activeWithEmail().get(3);
        access.grant(schoolA, user, "student:create", "student:update", "student:health:update");
        var token = access.token(schoolA, user);
        var url = base + path;
        putJson(token, url, """
                {"student":{"firstName":"Neha"},"sections":{},"step":"personal","saved":[]}
                """).andExpect(status().isOk());
        postJson(token, url + "/submit", "{\"version\":0}").andExpect(status().isBadRequest());
        var complete = draft("0", """
                {"personal":{"data":{"nickname":"Nia"}},
                 "address":{"data":{"mapLatitude":0,"mapLongitude":1,"permanentSameAsCurrent":false}},
                 "parents":{"data":{"parents":[{"relationship":"FATHER","fullName":"Rajesh Sharma","mobile":"9000000001","primary":true}],
                   "emergencyContact":{"name":"Rajesh Sharma","relation":"Father","phone":"9000000001"}}},
                 "previous-institution":{"data":{"firstTimeAdmission":true}},"documents":{"data":{}},
                 "health":{"data":{"emergencyTreatmentConsent":true,"allergies":"Pollen"}}}
                """);
        putJson(token, url, complete.replace("Consent\":true", "Consent\":false")).andExpect(status().isBadRequest());
        putJson(token, url, complete.replace("allergies", "counsellingNote")).andExpect(status().isForbidden());
        getJson(token, url).andExpect(jsonPath("$.version").value(0));
        putJson(token, url, complete).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        getJson(registrar, url).andExpect(status().isNotFound());
        postJson(registrarB, "/api/v1/" + schoolB.slug() + "/students" + path + "/submit", "{\"version\":1}")
                .andExpect(status().isNotFound());
        postJson(token, url + "/submit", "{\"version\":0}").andExpect(status().isConflict());
        var response = postJson(token, url + "/submit", "{\"version\":1}").andExpect(status().isOk()).andReturn().getResponse();
        Number id = JsonPath.read(response.getContentAsString(), "$.id");
        String sections = base + "/" + id + "/sections/";
        getJson(token, sections + "personal").andExpect(jsonPath("$.data.nickname").value("Nia"));
        getJson(token, sections + "address").andExpect(jsonPath("$.data.permanentSameAsCurrent").value(false))
                .andExpect(jsonPath("$.data.mapLatitude").value(0.0));
        getJson(token, sections + "parents").andExpect(jsonPath("$.data.emergencyContact.name").value("Rajesh Sharma"));
        getJson(token, sections + "previous-institution").andExpect(jsonPath("$.data.firstTimeAdmission").value(true));
        getJson(token, sections + "health").andExpect(jsonPath("$.data.emergencyTreatmentConsent").value(true));
        getJson(registrar, sections + "health").andExpect(status().isForbidden());
    }

    @Test
    void restrictedAndInvalidSectionsNeverCreateAStudent() throws Exception {
        var url = base + path;
        putJson(registrar, url, draft("null", "{\"health\":{\"data\":{}}}")).andExpect(status().isForbidden());
        putJson(registrar, url, draft("null", "{\"address\":{\"data\":{\"residenceType\":\"INVALID\"}}}")).andExpect(status().isOk());
        getJson(viewer, url).andExpect(status().isForbidden());
        access.grant(schoolA, schoolA.activeWithEmail().get(3), "student:create");
        getJson(access.token(schoolA, schoolA.activeWithEmail().get(3)), url).andExpect(status().isNotFound());
        getJson(registrarB, "/api/v1/" + schoolB.slug() + "/students" + path).andExpect(status().isNotFound());
        getJson(registrarNoApp, "/api/v1/" + noStudentApp.slug() + "/students/drafts").andExpect(status().isForbidden());
        postJson(registrar, url + "/submit", "{\"version\":0}").andExpect(status().is4xxClientError());
        getJson(registrar, base).andExpect(jsonPath("$.totalElements").value(0));
        getJson(registrar, base + "/drafts").andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(delete(url + "?version=0").header("Authorization", registrar)).andExpect(status().isOk());
        getJson(registrar, url).andExpect(status().isNotFound());
    }
}
