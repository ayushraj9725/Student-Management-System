package com.student.management.students.api;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CustomAnswerApiTest extends StudentApiTestBase {
    private String student;
    private String settings;

    @BeforeEach
    void createProfile() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        student = base + "/" + createStudent(registrar, schoolA.slug(),
                studentBody("Ravi", "Singh", "2016-05-12", "9876543210", cls, null, null));
        settings = base + "/settings/custom-fields";
    }

    private String define(String section, String code, String type, String options) throws Exception {
        String field = """
                {"code":"%s","label":"%s","section":"%s","dataType":"%s","required":true,
                 "sensitive":false,"retired":false,"sortOrder":0%s}
                """.formatted(code, code, section, type, options);
        postJson(manager, settings, field).andExpect(status().isCreated());
        return field;
    }

    private ResultActions save(String section, int version, String values) throws Exception {
        return putJson(registrar, student + "/sections/" + section,
                "{\"version\":" + version + ",\"data\":{},\"customValues\":" + values + "}");
    }

    @Test
    void requiredFieldsAllowShortAdmissionAndPartialSavesWithoutAcceptingDefaults() throws Exception {
        String route = define("ADDRESS", "route", "DROPDOWN", ",\"options\":[\"East\",\"West\"],\"defaultValue\":\"East\"");
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        String child = base + "/" + createStudent(registrar, schoolA.slug(),
                studentBody("Mira", "Singh", "2017-05-12", "9876543211", cls, null, null));
        String address = child + "/sections/address";
        putJson(registrar, address, """
                {"version":1,"data":{"currentCity":"Pune"}}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.customFields[0].field.required").value(true))
                .andExpect(jsonPath("$.customFields[0].suggested").value(true));
        getJson(registrar, child + "/completion").andExpect(jsonPath("$.sections.address.missingItems", hasItem("route")));
        putJson(registrar, address, """
                {"version":2,"data":{},"customValues":{"route":"East"}}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.customFields[0].suggested").value(false));
        getJson(registrar, address).andExpect(jsonPath("$.data.currentCity").value("Pune"))
                .andExpect(jsonPath("$.customFields[0].value").value("East"))
                .andExpect(jsonPath("$.customFields[0].suggested").value(false));
        String optional = route.replace("{", "{\"version\":0,").replace("\"required\":true", "\"required\":false");
        putJson(manager, settings + "/route", optional).andExpect(status().isOk());
        getJson(registrar, student + "/sections/address").andExpect(jsonPath("$.customFields[0].field.required").value(false));
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.sections.address.missingItems", not(hasItem("route"))));
    }

    @Test
    void validatesAllTypesAndRollsBackTheWholeEdit() throws Exception {
        define("PERSONAL", "amount", "NUMBER", "");
        define("PERSONAL", "date", "DATE", "");
        define("PERSONAL", "group", "DROPDOWN", ",\"options\":[\"A\",\"B\"],\"defaultValue\":\"A\"");
        define("PERSONAL", "note", "TEXT", "");
        String url = student + "/sections/personal";
        getJson(registrar, url).andExpect(jsonPath("$.customFields[2].value").value("A"));
        for (String invalid : List.of("null", "{\"amount\":false}", "{\"amount\":\"x\"}", "{\"group\":\"C\"}",
                "{\"note\":4}", "{\"date\":\"2026-02-29\"}", "{\"other\":null}")) {
            save("personal", 1, invalid).andExpect(status().isBadRequest());
        }
        putJson(registrar, url, """
                {"version":1,"data":{"nickname":"Changed"},"customValues":{"amount":15,"date":"bad"}}
                """).andExpect(status().isBadRequest());
        getJson(registrar, url).andExpect(jsonPath("$.data.nickname").doesNotExist())
                .andExpect(jsonPath("$.customFields[0].value").doesNotExist());
        getJson(registrar, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
        save("personal", 1, """
                {"amount":0,"date":"2024-02-29","group":"B","note":"Stop"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        save("personal", 1, "{}").andExpect(status().isConflict());
        save("personal", 2, "{\"group\":null}").andExpect(status().isOk());
        getJson(registrar, url).andExpect(jsonPath("$.customFields[0].value").value("0"))
                .andExpect(jsonPath("$.customFields[2].value").doesNotExist());
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.sections.personal.missingItems", contains("Nationality", "group")));
    }

    @Test
    void sectionAndTenantChecksApplyToAnswersRetirementAndHistory() throws Exception {
        String field = define("CUSTOM", "bus", "TEXT", "");
        String url = student + "/sections/custom";
        getJson(viewer, url).andExpect(status().isForbidden());
        getJson(manager, url).andExpect(status().isForbidden());
        getJson(registrarB, url.replace(schoolA.slug(), schoolB.slug())).andExpect(status().isNotFound());
        save("address", 1, "{\"bus\":\"North\"}").andExpect(status().isBadRequest());
        save("custom", 1, "{\"bus\":\"North\"}").andExpect(status().isOk());
        getJson(registrar, url).andExpect(jsonPath("$.customFields[0].value").value("North"));
        String update = field.replace("{", "{\"version\":0,");
        putJson(manager, settings + "/bus", update.replace("CUSTOM", "PARENTS")).andExpect(status().isBadRequest());
        putJson(manager, settings + "/bus", update.replace("retired\":false", "retired\":true")).andExpect(status().isOk());
        getJson(registrar, url).andExpect(jsonPath("$.customFields", empty()));
        save("custom", 2, "{\"bus\":null}").andExpect(status().isBadRequest());
        getJson(registrar, student + "/history").andExpect(jsonPath("$.content[0].newValue").value("North"));
        getJson(viewer, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
        assertEquals(1, count("SELECT count(*) FROM sd_custom_field_value WHERE organization_id=? AND field_value='North'", schoolA.id()));
    }

    @Test
    void customPermissionsDistinguishReadingFromClearingASuggestion() throws Exception {
        define("CUSTOM", "route", "TEXT", ",\"defaultValue\":\"East\"");
        String url = student + "/sections/custom";
        String clear = """
                {"version":1,"data":{},"customValues":{"route":null}}
                """;
        access.grant(schoolA, schoolA.activeWithEmail().get(3), "student:custom:read");
        getJson(plain, url).andExpect(jsonPath("$.canUpdate").value(false))
                .andExpect(jsonPath("$.customFields[0].value").value("East"));
        putJson(plain, url, clear).andExpect(status().isForbidden());
        access.grant(schoolA, schoolA.activeWithEmail().get(2), "student:custom:update");
        putJson(viewer, url, clear).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        getJson(plain, url).andExpect(jsonPath("$.customFields[0].value").doesNotExist())
                .andExpect(jsonPath("$.customFields[0].suggested").value(false));
    }

    @Test
    void usedDropdownKeepsItsOptionsAndPrivacy() throws Exception {
        String field = define("CUSTOM", "route", "DROPDOWN", ",\"options\":[\"East\",\"West\"]");
        save("custom", 1, "{\"route\":\"West\"}").andExpect(status().isOk());
        String update = field.replace("{", "{\"version\":0,");
        putJson(manager, settings + "/route", update.replace(",\"West\"", "")).andExpect(status().isBadRequest());
        putJson(manager, settings + "/route", update.replace("\"sensitive\":false", "\"sensitive\":true"))
                .andExpect(status().isBadRequest());
        getJson(registrar, student + "/sections/custom").andExpect(jsonPath("$.customFields[0].value").value("West"));
    }

    @Test
    void healthAnswersRequireConsentAndNeverLeak() throws Exception {
        define("HEALTH", "care", "TEXT", "");
        access.grant(schoolA, schoolA.activeWithEmail().get(3), "student:health:update");
        String url = student + "/sections/health";
        String edit = """
                {"version":1,"data":{"emergencyTreatmentConsent":true},"customValues":{"care":"private note"}}
                """;
        putJson(registrar, url, edit).andExpect(status().isForbidden());
        putJson(plain, url, edit.replace("true", "false")).andExpect(status().isBadRequest());
        putJson(plain, url, edit).andExpect(status().isOk()).andExpect(jsonPath("$.customFields[0].value").value("********"));
        getJson(plain, student + "/history").andExpect(content().string(not(containsString("private note"))));
        getJson(registrar, student + "/history").andExpect(jsonPath("$.totalElements").value(0));
        getJson(registrar, student + "/completion").andExpect(content().string(not(containsString("care"))));
    }

    @Test
    void sectionOnlyPermissionsAndMaskingApplyToEveryForm() throws Exception {
        define("PARENTS", "family", "TEXT", "");
        define("PREVIOUS_INSTITUTION", "course", "TEXT", "");
        String sensitive = """
                {"code":"gate","label":"Gate code","section":"ADDRESS","dataType":"TEXT","required":false,
                 "sensitive":true,"retired":false,"sortOrder":0}
                """;
        postJson(manager, settings, sensitive).andExpect(status().isCreated());
        save("parents", 1, "{\"family\":\"a\"}").andExpect(status().isOk());
        getJson(viewer, student + "/sections/parents").andExpect(jsonPath("$.customFields[0].value").value("a"));
        putJson(viewer, student + "/sections/parents", "{\"version\":2,\"data\":{},\"customValues\":{\"family\":null}}")
                .andExpect(status().isForbidden());
        save("previous-institution", 2, "{\"course\":\"Science\"}").andExpect(status().isOk());
        save("address", 3, "{\"gate\":\"hidden value\"}").andExpect(jsonPath("$.customFields[0].value").value("********"));
        save("address", 4, "{\"gate\":\"********\"}").andExpect(jsonPath("$.version").value(4));
        getJson(registrar, student + "/history").andExpect(jsonPath("$.content[0].newValue").value("********"))
                .andExpect(content().string(not(containsString("hidden value"))));
        getJson(viewer, student + "/history").andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void listValidationUsesTheStudentsSchoolAndPreservesInactiveAnswers() throws Exception {
        String list = base + "/settings/lookups/MOTHER_TONGUE";
        String choice = "{\"code\":\"BHO\",\"active\":true,\"label\":\"Bhojpuri\",\"sortOrder\":0}";
        String url = student + "/sections/personal";
        String edit = "{\"version\":1,\"data\":{\"nationalityCode\":\"IN\",\"motherTongueCode\":\"BHO\"}}";
        postJson(registrarB, list.replace(schoolA.slug(), schoolB.slug()), choice).andExpect(status().isCreated());
        putJson(registrar, url, edit).andExpect(status().isBadRequest());
        postJson(manager, list, choice).andExpect(status().isCreated());
        putJson(registrar, url, edit.replace("BHO", "bho")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.motherTongueCode").value("BHO"));
        putJson(manager, list + "/BHO", choice.replace("{", "{\"version\":0,").replace("true", "false"))
                .andExpect(status().isOk());
        putJson(registrar, url, "{\"version\":2,\"data\":{\"nickname\":\"Sam\"}}")
                .andExpect(jsonPath("$.data.motherTongueCode").value("BHO"));
        putJson(registrar, url, "{\"version\":3,\"data\":{\"motherTongueCode\":null}}").andExpect(status().isOk());
        putJson(registrar, url, edit.replace("version\":1", "version\":4")).andExpect(status().isBadRequest());
    }

    @Test
    void validatesBoardMediumAndParentQualificationAgainstTheirOwnLists() throws Exception {
        String previous = student + "/sections/previous-institution";
        String edit = """
                {"version":1,"data":{"boardOrUniversity":"State","mediumOfInstruction":"EN"}}
                """;
        putJson(registrar, previous, edit.replace("EN", "IN")).andExpect(status().isBadRequest());
        putJson(registrar, previous, edit).andExpect(status().isOk()).andExpect(jsonPath("$.data.boardOrUniversity").value("STATE"));
        String family = """
                {"version":2,"data":{"parents":[{"relationship":"FATHER","qualification":"Graduate"}]}}
                """;
        putJson(registrar, student + "/sections/parents", family.replace("Graduate", "STATE")).andExpect(status().isBadRequest());
        putJson(registrar, student + "/sections/parents", family).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.parents[0].qualification").value("GRADUATE"));
    }

    @Test
    void readingTwentyFieldsCostsTheSameAsReadingOne(@Autowired EntityManagerFactory factory) throws Exception {
        String url = student + "/sections/documents";
        define("DOCUMENTS", "doc", "TEXT", "");
        getJson(viewer, url).andExpect(status().isForbidden());
        putJson(viewer, url, "{\"version\":1,\"data\":{},\"customValues\":{\"doc\":\"one\"}}")
                .andExpect(status().isForbidden());
        save("documents", 1, "{\"doc\":\"one\"}").andExpect(status().isOk());
        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        boolean wasEnabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            long before = stats.getPrepareStatementCount();
            getJson(registrar, url).andExpect(jsonPath("$.customFields[0].value").value("one"));
            long single = stats.getPrepareStatementCount() - before;
            for (int i = 1; i < 20; i++) define("DOCUMENTS", "doc_" + i, "TEXT", "");
            before = stats.getPrepareStatementCount();
            getJson(registrar, url).andExpect(jsonPath("$.customFields", hasSize(20)));
            assertEquals(single, stats.getPrepareStatementCount() - before);
        } finally {
            stats.setStatisticsEnabled(wasEnabled);
        }
    }
}
