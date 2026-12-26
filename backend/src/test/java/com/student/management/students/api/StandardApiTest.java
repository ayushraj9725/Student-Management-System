package com.student.management.students.api;

import org.junit.jupiter.api.Test;
import com.student.management.platform.api.OrganizationCreated;
import com.student.management.platform.enums.InstitutionType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StandardApiTest extends StudentApiTestBase {

    private String url(String slug) {
        return "/api/v1/" + slug + "/students/settings/standards";
    }

    @Test
    void aSchoolGetsTheDefaultClassesOnceAndTheyAreSeparatePerSchool() throws Exception {
        assertEquals(15, count("SELECT COUNT(*) FROM sd_standard WHERE organization_id = ?", schoolA.id()));
        events.publishEvent(new OrganizationCreated(schoolA.id(), InstitutionType.SCHOOL));
        jdbc.update("DELETE FROM sd_standard WHERE organization_id = ?", schoolB.id());
        getJson(registrarB, url(schoolB.slug())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        getJson(registrar, url(schoolA.slug())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(15))
                .andExpect(jsonPath("$[0].name").value("Nursery")).andExpect(jsonPath("$[14].name").value("Class 12"));
        getJson(registrar, url(schoolA.slug())).andExpect(jsonPath("$.length()").value(15));
        assertEquals(15, count("SELECT COUNT(*) FROM sd_standard WHERE organization_id = ?", schoolA.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM sd_standard WHERE organization_id = ?", schoolB.id()));
    }

    @Test
    void aCollegeStartsWithNoCoursesAndAddsItsOwn() throws Exception {
        jdbc.update("UPDATE organizations SET institution_type = 'COLLEGE' WHERE id = ?", schoolB.id());
        jdbc.update("DELETE FROM sd_standard WHERE organization_id = ?", schoolB.id());
        events.publishEvent(new OrganizationCreated(schoolB.id(), InstitutionType.COLLEGE));
        String urlB = url(schoolB.slug());
        getJson(registrarB, urlB).andExpect(jsonPath("$.length()").value(0));
        postJson(registrarB, urlB, "{\"name\":\"B.Com Sem 1\"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true)).andExpect(jsonPath("$.sortOrder").value(1));
        getJson(registrarB, urlB).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void renamingKeepsInactiveFlagAndZeroOrderWhenFieldsAreOmittedOrNull() throws Exception {
        String catalog = url(schoolA.slug());
        postJson(manager, catalog, """
                {"name":"  Foundation  ","active":false,"sortOrder":0}
                """).andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Foundation"))
                .andExpect(jsonPath("$.active").value(false)).andExpect(jsonPath("$.sortOrder").value(0));
        String course = catalog + "/" + standardId(manager, schoolA.slug(), "Foundation");
        putJson(manager, course, "{\"name\":\"Foundation A\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false)).andExpect(jsonPath("$.sortOrder").value(0));
        putJson(manager, course, "{\"name\":\"Foundation B\",\"active\":null,\"sortOrder\":null}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false)).andExpect(jsonPath("$.sortOrder").value(0));
    }

    @Test
    void managerAddsRenamesAndDeactivatesButNeverDeletes() throws Exception {
        getJson(manager, url(schoolA.slug()));
        postJson(manager, url(schoolA.slug()), "{\"name\":\"Class 5\"}").andExpect(status().isConflict());
        postJson(manager, url(schoolA.slug()), "{\"name\":\"class 5\"}").andExpect(status().isConflict());
        Long id = standardId(manager, schoolA.slug(), "Class 5");
        putJson(manager, url(schoolA.slug()) + "/" + id, "{\"name\":\"Grade 5\",\"sortOrder\":50}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Grade 5")).andExpect(jsonPath("$.active").value(true));
        putJson(manager, url(schoolA.slug()) + "/" + id, "{\"name\":\"Class 6\"}").andExpect(status().isConflict());
        putJson(manager, url(schoolA.slug()) + "/" + id, "{\"name\":\"Grade 5\",\"active\":false}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        postJson(registrar, base, studentBody("Aarav", "Sharma", "2016-05-12", "9876543210", id, null, null))
                .andExpect(status().isBadRequest());
        putJson(manager, url(schoolA.slug()) + "/999999", "{\"name\":\"X\"}").andExpect(status().isNotFound());
        putJson(manager, url(schoolA.slug()) + "/" + id, "{\"name\":\" \"}").andExpect(status().isBadRequest());
    }

    @Test
    void settingsNeedTheManagePermissionAndStaySeparatePerSchool() throws Exception {
        getJson(registrar, url(schoolA.slug()));
        Long id = standardId(registrar, schoolA.slug(), "Class 5");
        postJson(registrar, url(schoolA.slug()), "{\"name\":\"New\"}").andExpect(status().isForbidden());
        putJson(registrar, url(schoolA.slug()) + "/" + id, "{\"name\":\"New\"}").andExpect(status().isForbidden());
        getJson(plain, url(schoolA.slug())).andExpect(status().isForbidden());
        putJson(registrarB, url(schoolB.slug()) + "/" + id, "{\"name\":\"Hijack\"}").andExpect(status().isNotFound());
        putJson(registrarB, url(schoolA.slug()) + "/" + id, "{\"name\":\"Hijack\"}").andExpect(status().isNotFound());
        assertEquals("Class 5", jdbc.queryForObject("SELECT name FROM sd_standard WHERE id = ?", String.class, id));
    }
}