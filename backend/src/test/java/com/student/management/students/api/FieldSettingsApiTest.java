package com.student.management.students.api;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class FieldSettingsApiTest extends StudentApiTestBase {
    private static final String FIELD = """
            {"code":"bus","label":"Bus stop","section":"CUSTOM","dataType":"TEXT","required":false,
             "sensitive":false,"retired":false,"sortOrder":0}
            """;
    private static final String CHOICE = """
            {"code":"BHO","label":"Bhojpuri","active":true,"sortOrder":0}
            """;

    @Test
    void invalidDefinitionsAndPagingAreRejected() throws Exception {
        String url = base + "/settings/custom-fields";
        getJson(manager, url + "?size=101").andExpect(status().isBadRequest());
        postJson(manager, url, FIELD.replace("\"required\":false", "\"required\":null")).andExpect(status().isBadRequest());
        postJson(manager, url, FIELD.replace("{", "{\"organizationId\":123,")).andExpect(status().isBadRequest());
        String dropdown = FIELD.replace("TEXT", "DROPDOWN");
        postJson(manager, url, dropdown.replace("{", "{\"options\":[\"A\",\"a\"],")).andExpect(status().isBadRequest());
        postJson(manager, url, dropdown.replace("{", "{\"options\":[\"A\"],\"defaultValue\":\"B\","))
                .andExpect(status().isBadRequest());
        postJson(manager, url, FIELD.replace("TEXT", "DROPDOWN")).andExpect(status().isBadRequest());
        postJson(manager, url, FIELD.replace("TEXT", "NUMBER").replace("{", "{\"defaultValue\":\"x\","))
                .andExpect(status().isBadRequest());
        postJson(manager, url, FIELD.replace("CUSTOM", "HEALTH").replace("{", "{\"defaultValue\":\"note\","))
                .andExpect(status().isBadRequest());
        getJson(manager, url).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void definitionsAreScopedAndVersioned() throws Exception {
        String url = base + "/settings/custom-fields";
        getJson(registrar, url).andExpect(status().isForbidden());
        postJson(registrar, url, FIELD).andExpect(status().isForbidden());
        postJson(manager, url, FIELD).andExpect(status().isCreated()).andExpect(jsonPath("$.version").value(0));
        postJson(manager, url, FIELD).andExpect(status().isConflict());
        String update = FIELD.replace("{", "{\"version\":0,").replace("Bus stop", "Bus route");
        putJson(registrar, url + "/bus", update).andExpect(status().isForbidden());
        String other = url.replace(schoolA.slug(), schoolB.slug());
        getJson(registrarB, other).andExpect(jsonPath("$.totalElements").value(0));
        putJson(registrarB, other + "/bus", update).andExpect(status().isNotFound());
        putJson(manager, url + "/bus", update.replace("TEXT", "DATE")).andExpect(status().isBadRequest());
        putJson(manager, url + "/bus", update.replace("bus", "route")).andExpect(status().isBadRequest());
        putJson(manager, url + "/bus", update).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        putJson(manager, url + "/bus", update).andExpect(status().isConflict());
    }

    @Test
    void settingsRequireEntitlementAndAnActiveSchoolForWrites() throws Exception {
        String url = base + "/settings/custom-fields";
        access.grant(noStudentApp, noStudentApp.activeWithEmail().getFirst(), "student:manage");
        postJson(registrarNoApp, url.replace(schoolA.slug(), noStudentApp.slug()), FIELD).andExpect(status().isForbidden());
        jdbc.update("UPDATE organizations SET status='SUSPENDED' WHERE id=?", schoolA.id());
        getJson(manager, url).andExpect(status().isOk());
        postJson(manager, url, FIELD).andExpect(status().isForbidden());
        postJson(manager, base + "/settings/lookups/MOTHER_TONGUE", CHOICE).andExpect(status().isForbidden());
    }

    @Test
    void concurrentLastSlotCannotExceedTwenty() throws Exception {
        String url = base + "/settings/custom-fields";
        for (int i = 0; i < 19; i++) {
            postJson(manager, url, FIELD.replace("bus", "field_" + i)).andExpect(status().isCreated());
        }
        try (var pool = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var results = List.of("left", "right").stream().map(code -> pool.submit(() -> {
                start.await();
                return postJson(manager, url, FIELD.replace("bus", code)).andReturn().getResponse().getStatus();
            })).toList();
            start.countDown();
            var statuses = List.of(results.getFirst().get(), results.getLast().get());
            assertEquals(List.of(201, 409), statuses.stream().sorted().toList());
        }
        postJson(manager, url, FIELD).andExpect(status().isConflict());
        getJson(manager, url + "?size=5").andExpect(jsonPath("$.totalElements").value(20))
                .andExpect(jsonPath("$.content.length()").value(5));
        String retire = FIELD.replace("bus", "field_0").replace("{", "{\"version\":0,").replace("retired\":false", "retired\":true");
        putJson(manager, url + "/field_0", retire).andExpect(status().isOk());
        postJson(manager, url, FIELD).andExpect(status().isCreated());
    }

    @Test
    void sharedAndTenantChoicesStaySeparate() throws Exception {
        String url = base + "/settings/lookups/MOTHER_TONGUE";
        getJson(plain, url).andExpect(status().isForbidden());
        getJson(registrar, url).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].global").value(true));
        postJson(registrar, url, CHOICE).andExpect(status().isForbidden());
        postJson(manager, url, CHOICE.replace("BHO", "HI")).andExpect(status().isConflict());
        postJson(manager, url, CHOICE).andExpect(status().isCreated()).andExpect(jsonPath("$.global").value(false));
        String update = CHOICE.replace("{", "{\"version\":0,").replace("true", "false");
        putJson(registrar, url + "/BHO", update).andExpect(status().isForbidden());
        putJson(manager, url + "/HI", update.replace("BHO", "HI")).andExpect(status().isNotFound());
        String other = url.replace(schoolA.slug(), schoolB.slug());
        putJson(registrarB, other + "/BHO", update).andExpect(status().isNotFound());
        getJson(registrarB, other).andExpect(jsonPath("$.totalElements").value(3));
        getJson(registrar, url).andExpect(jsonPath("$.content[0].code").value("BHO"));
        putJson(manager, url + "/BHO", update).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        putJson(manager, url + "/BHO", update).andExpect(status().isConflict());
        getJson(registrar, url).andExpect(jsonPath("$.totalElements").value(3));
        getJson(registrar, url + "?includeInactive=true").andExpect(status().isForbidden());
        getJson(manager, url + "?includeInactive=true").andExpect(jsonPath("$.totalElements").value(4));
    }
}
