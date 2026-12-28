package com.student.management.students.api;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CompletionReportApiTest extends StudentApiTestBase {
    private String report;
    private Long standard;
    private Long id;

    @BeforeEach
    void register() throws Exception {
        standard = standardId(registrar, schoolA.slug(), "Class 5");
        id = createStudent(registrar, schoolA.slug(), studentBody("Mira", "Rao", "2016-05-12", "9876543210", standard, null, null));
        report = base + "/completion-report";
    }

    @Test
    void filtersBeforePagingWithoutExposingOtherSectionsOrSchools() throws Exception {
        var other = standardId(registrar, schoolA.slug(), "Class 6");
        createStudent(registrar, schoolA.slug(), studentBody("Raj", "Shah", "2016-06-12", "9876543211", other, null, null));
        getJson(registrar, report + "?size=1&page=1").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].fullName").value("Raj Shah"));
        getJson(registrar, report + "?standardId=" + standard + "&status=ACTIVE").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].completionPercent").value(43))
                .andExpect(jsonPath("$.content[0].sections.personal.missingItems", hasItem("Nationality")))
                .andExpect(jsonPath("$.content[0].sections.health").doesNotExist());
        getJson(registrar, report + "?status=INACTIVE").andExpect(jsonPath("$.totalElements").value(0));
        getJson(viewer, report).andExpect(jsonPath("$.content[0].sections", aMapWithSize(1)))
                .andExpect(jsonPath("$.content[0].sections.parents").exists());
        getJson(viewer, report + "?section=documents").andExpect(status().isForbidden());
        getJson(registrar, report + "?section=health").andExpect(status().isForbidden());
        access.grant(schoolA, schoolA.activeWithEmail().get(3), "student:health:read");
        getJson(plain, report + "?section=health").andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].sections.health.missingItems", hasItem("Emergency medical treatment consent")));
        getJson(manager, report).andExpect(status().isForbidden());
        getJson(registrarB, report.replace(schoolA.slug(), schoolB.slug())).andExpect(jsonPath("$.totalElements").value(0));
        getJson(registrarNoApp, report.replace(schoolA.slug(), noStudentApp.slug())).andExpect(status().isForbidden());
        for (String filter : new String[]{"section=invalid", "status=invalid", "standardId=0", "page=-1", "size=101"}) {
            getJson(registrar, report + "?" + filter).andExpect(status().isBadRequest());
        }
    }

    @Test
    void settingsAndExpiryApplyWithoutEditingTheStudent() throws Exception {
        String docs = report + "?section=documents";
        getJson(registrar, docs).andExpect(jsonPath("$.content[0].sections.documents.missingItems", hasItem("Photo: pending")));
        jdbc.update("UPDATE sd_document_type SET active=FALSE WHERE organization_id=? AND name<>'Photo'", schoolA.id());
        jdbc.update("""
                INSERT INTO sd_student_document(organization_id,student_id,document_type_id,status,expiry_date,created_at)
                SELECT organization_id,?,id,'VERIFIED',?,CURRENT_TIMESTAMP FROM sd_document_type WHERE organization_id=? AND active=TRUE
                """, id, LocalDate.now(), schoolA.id());
        getJson(registrar, docs).andExpect(jsonPath("$.totalElements").value(0));
        jdbc.update("UPDATE sd_student_document SET expiry_date=? WHERE student_id=?", LocalDate.now().minusDays(1), id);
        getJson(registrar, docs).andExpect(jsonPath("$.content[0].sections.documents.missingItems", contains("Photo: expired")));
        String custom = report + "?section=custom";
        getJson(registrar, custom).andExpect(jsonPath("$.totalElements").value(0));
        postJson(manager, base + "/settings/custom-fields", """
                {"code":"stop","label":"Bus stop","section":"CUSTOM","dataType":"TEXT","required":true,
                 "sensitive":true,"retired":false,"sortOrder":0}
                """).andExpect(status().isCreated());
        getJson(registrar, custom).andExpect(jsonPath("$.content[0].sections.custom.missingItems", contains("Bus stop")));
        putJson(registrar, base + "/" + id + "/sections/custom", """
                {"version":1,"data":{},"customValues":{"stop":"Hill Road"}}
                """).andExpect(status().isOk());
        getJson(registrar, custom).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void pageLookupsStayBatched(@Autowired EntityManagerFactory factory) throws Exception {
        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        boolean enabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            getJson(registrar, report).andExpect(status().isOk());
            long before = stats.getPrepareStatementCount();
            getJson(registrar, report).andExpect(status().isOk());
            long baseline = stats.getPrepareStatementCount() - before;
            createStudent(registrar, schoolA.slug(), studentBody("Raj", "Shah", "2016-06-12", "9876543211", standard, null, null));
            before = stats.getPrepareStatementCount();
            getJson(registrar, report).andExpect(jsonPath("$.content", hasSize(2)));
            assertEquals(baseline, stats.getPrepareStatementCount() - before);
        } finally {
            stats.setStatisticsEnabled(enabled);
        }
    }
}
