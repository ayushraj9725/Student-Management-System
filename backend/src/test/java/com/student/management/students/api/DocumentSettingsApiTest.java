package com.student.management.students.api;

import com.jayway.jsonpath.JsonPath;
import com.student.management.platform.api.OrganizationCreated;
import com.student.management.platform.enums.InstitutionType;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DocumentSettingsApiTest extends StudentApiTestBase {
    @Test
    void defaultsAndVersionedCustomTypesAreSchoolScoped() throws Exception {
        String types = base + "/settings/document-types";
        events.publishEvent(new OrganizationCreated(schoolA.id(), InstitutionType.SCHOOL));
        getJson(registrar, types).andExpect(status().isForbidden());
        getJson(manager, types).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(7)))
                .andExpect(jsonPath("$[0].name").value("Photo")).andExpect(jsonPath("$[5].sensitive").value(true));
        String custom = """
                {"name":"  School record  ","active":true,"requirement":"M","sensitive":false,"sortOrder":0}
                """;
        postJson(manager, types, custom.replace("\"M\"", "\"C\"")).andExpect(status().isBadRequest());
        postJson(manager, types, custom.replace("true", "null")).andExpect(status().isBadRequest());
        String created = postJson(manager, types, custom).andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("School record")).andExpect(jsonPath("$.sortOrder").value(0))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(created, "$.id");
        postJson(manager, types, custom.replace("School", "school")).andExpect(status().isConflict());
        String update = custom.replace("true", "false").replace("{", "{\"version\":0,");
        putJson(registrarB, types.replace(schoolA.slug(), schoolB.slug()) + "/" + id, update).andExpect(status().isNotFound());
        putJson(manager, types + "/" + id, update).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.version").value(1));
        putJson(manager, types + "/" + id, update).andExpect(status().isConflict());
        getJson(registrarB, types.replace(schoolA.slug(), schoolB.slug())).andExpect(jsonPath("$", hasSize(7)));
    }

    @Test
    void conditionsFollowTheClaimNotTheSocialCategoryAndChangeImmediately() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        Long id = createStudent(registrar, schoolA.slug(), studentBody("Ravi", "Singh", "2016-05-12", "9876543210", cls, null, null));
        String student = base + "/" + id;
        putJson(registrar, student + "/sections/personal", """
                {"version":1,"data":{"socialCategory":"SC"}}
                """).andExpect(status().isOk());
        getJson(registrar, student + "/documents").andExpect(jsonPath("$.items[6].required").value(false));
        putJson(registrar, student + "/sections/personal", """
                {"version":2,"data":{"categoryBenefitClaimed":true}}
                """).andExpect(status().isOk());
        putJson(registrar, student + "/sections/previous-institution", """
                {"version":3,"data":{"firstTimeAdmission":false}}
                """).andExpect(status().isOk());
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.sections.documents.missingItems",
                contains("Photo: pending", "Birth certificate: pending", "Transfer certificate: pending", "Category certificate: pending")));
        getJson(registrar, student + "/documents").andExpect(jsonPath("$.items[2].required").value(true))
                .andExpect(jsonPath("$.items[6].required").value(true));
        putJson(registrar, student + "/sections/personal", """
                {"version":4,"data":{"categoryBenefitClaimed":false}}
                """).andExpect(status().isOk());
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.sections.documents.missingItems", hasSize(3)));
    }
}
