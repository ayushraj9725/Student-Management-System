package com.student.management.students.api;

import jakarta.persistence.EntityManagerFactory;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StudentReportApiTest extends StudentApiTestBase {
    @Autowired EntityManagerFactory factory;
    @Autowired PlatformTransactionManager transactions;
    private Long id;
    private String student;

    @BeforeEach
    void setUpReports() throws Exception {
        var cls = standardId(registrar, schoolA.slug(), "Class 5");
        id = createStudent(registrar, schoolA.slug(), studentBody("Ravi", "Singh", "2016-05-12", "9876543210", cls, null, null));
        student = base + "/" + id;
        var users = schoolA.activeWithEmail();
        access.grant(schoolA, users.get(1), "student:export", "student:read", "student:health:update", "student:reveal");
        access.grant(schoolA, users.get(2), "student:export", "student:parents:read");
        access.grant(schoolA, users.get(3), "student:export");
        access.grant(schoolA, users.get(4), "student:export", "student:read");
    }

    private int logs(String action) {
        return count("SELECT COUNT(*) FROM sd_access_log WHERE organization_id=? AND student_id=? AND action=?",
                schoolA.id(), id, action);
    }

    private String pdf(String user, String path) throws Exception {
        var bytes = getJson(user, student + path).andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andReturn().getResponse().getContentAsByteArray();
        try (var document = Loader.loadPDF(bytes)) {
            String text = new PDFTextStripper().getText(document);
            if (text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.DEVANAGARI)) {
                boolean embedded = false;
                for (var page : document.getPages()) {
                    for (var name : page.getResources().getFontNames()) {
                        var font = page.getResources().getFont(name);
                        embedded |= font.getName().contains("Devanagari") && font.isEmbedded();
                    }
                }
                assertTrue(embedded, "Devanagari font must be embedded, not just tagged as text");
            }
            return text;
        }
    }

    @Test
    void requiresSectionExportSchoolAndEntitlement() throws Exception {
        access.grant(schoolB, schoolB.activeWithEmail().getFirst(), "student:export", "student:read");
        access.grant(noStudentApp, noStudentApp.activeWithEmail().getFirst(), "student:export", "student:read");
        for (String path : List.of("/preview", "/download", "/emergency-card")) {
            getJson(registrar, student + path).andExpect(status().isForbidden());
            getJson(plain, student + path).andExpect(status().isForbidden());
            getJson(registrarB, student.replace(schoolA.slug(), schoolB.slug()) + path).andExpect(status().isNotFound());
            getJson(registrarNoApp, student.replace(schoolA.slug(), noStudentApp.slug()) + path).andExpect(status().isForbidden());
        }
        getJson(manager, student + "/preview?sections=unknown").andExpect(status().isBadRequest());
        getJson(manager, student + "/download?sections=").andExpect(status().isBadRequest());
        getJson(viewer, student + "/download?sections=personal").andExpect(status().isForbidden());
        assertEquals(0, logs("DOWNLOAD") + logs("PREVIEW") + logs("EMERGENCY_CARD"));
    }

    @Test
    void selectedSectionsAreEscapedMaskedAndAuditedInBothFormats() throws Exception {
        postJson(manager, base + "/settings/custom-fields", """
                {"code":"route","label":"Bus & stop","section":"PERSONAL","dataType":"TEXT","required":true,
                 "sensitive":true,"retired":false,"sortOrder":0}
                """).andExpect(status().isCreated());
        putJson(registrar, student + "/sections/personal", """
                {"version":1,"data":{"governmentId":"123412341234","governmentIdConsent":true,"nameLocalScript":"रवि सिंह",
                "nickname":"<script>Test</script>","bloodGroup":"AB+"},"customValues":{"route":"HillRoad"}}
                """).andExpect(status().isOk());
        var sections = "?sections=personal,health";
        var html = getJson(deleter, student + "/preview" + sections).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html")).andExpect(header().exists("Content-Security-Policy"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(html.contains("&lt;script&gt;") && !html.contains("<script>"));
        assertTrue(html.indexOf("Bus &amp; stop") > html.indexOf("Government ID"));
        var masked = pdf(deleter, "/download" + sections);
        for (String text : List.of(html, masked)) {
            assertTrue(text.contains("रवि सिंह"), "Hindi name in logical character order");
            assertTrue(text.contains("********1234"), "Masked ID with last four digits");
            for (String hidden : List.of("Health", "Rajesh", "123412341234", "AB+", "HillRoad")) assertFalse(text.contains(hidden));
        }
        assertEquals(0, logs("REVEAL"));
        assertTrue(pdf(manager, "/download?sections=personal").contains("HillRoad"));
        assertEquals(3, logs("REVEAL"));
        getJson(manager, student + "/preview").andExpect(content().string(containsString("123412341234")));
        assertEquals(6, logs("REVEAL"));
        assertEquals(2, logs("PREVIEW"));
        assertEquals(2, logs("DOWNLOAD"));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void counsellingRequiresAdditionalPermissionAndDisclosureLogsRollBackTogether(CapturedOutput output) throws Exception {
        access.grant(schoolA, schoolA.activeWithEmail().get(3), "student:health:update", "student:health:counselling", "student:reveal");
        putJson(plain, student + "/sections/health", """
                {"version":1,"data":{"emergencyTreatmentConsent":true,"counsellingNote":"Restricted note",
                "measurement":{"measuredOn":"2024-01-01","heightCm":120}}}
                """).andExpect(status().isOk());
        getJson(manager, student + "/preview?sections=health").andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Restricted note"))))
                .andExpect(content().string(containsString("120")));
        int reveals = logs("REVEAL");
        new TransactionTemplate(transactions).executeWithoutResult(tx -> {
            assertDoesNotThrow(() -> {
                getJson(plain, student + "/preview").andExpect(status().isOk())
                        .andExpect(content().string(containsString("Restricted note")));
            });
            assertEquals(2, logs("PREVIEW"));
            assertTrue(logs("REVEAL") > reveals);
            tx.setRollbackOnly();
        });
        assertEquals(1, logs("PREVIEW"));
        assertEquals(reveals, logs("REVEAL"));
        assertEquals(1, output.getOut().lines().filter(line -> line.contains("operation=student_report outcome=success")).count());
        assertFalse(output.getOut().contains("Restricted note"));
    }

    @Test
    void cardIncludesOnlyPermittedEmergencyFields() throws Exception {
        putJson(registrar, student + "/sections/parents", """
                {"version":1,"data":{"emergencyContact":{"name":"Sita","relation":"Aunt","phone":"9000000000"}}}
                """).andExpect(status().isOk());
        putJson(manager, student + "/sections/health", """
                {"version":2,"data":{"emergencyTreatmentConsent":true,"allergies":"Peanuts","medication":"Prescription"}}
                """).andExpect(status().isOk());
        putJson(registrar, student + "/sections/personal", """
                {"version":3,"data":{"bloodGroup":"AB+"}}
                """).andExpect(status().isOk());
        String card = pdf(manager, "/emergency-card");
        for (String visible : List.of("Ravi Singh", "AB+", "Peanuts", "Sita", "9000000000")) assertTrue(card.contains(visible));
        assertFalse(card.contains("Prescription") || card.contains("Rajesh") || card.contains("Class 5"));
        assertEquals(2, logs("REVEAL"));
        String limited = pdf(viewer, "/emergency-card");
        assertTrue(limited.contains("Sita") && !limited.contains("Blood group") && !limited.contains("Allergies"));
        String masked = pdf(deleter, "/emergency-card");
        assertTrue(masked.contains("********") && !masked.contains("Peanuts") && !masked.contains("AB+"));
        assertEquals(3, logs("EMERGENCY_CARD"));
    }

    @Test
    void customFieldsAreBatchedAndSuspensionKeepsReadOnlyAccess() throws Exception {
        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        boolean enabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            getJson(deleter, student + "/preview").andExpect(status().isOk());
            long before = stats.getPrepareStatementCount();
            getJson(deleter, student + "/preview").andExpect(status().isOk());
            long baseline = stats.getPrepareStatementCount() - before;
            for (int i = 0; i < 4; i++) {
                postJson(manager, base + "/settings/custom-fields", """
                        {"code":"area%d","label":"Area %d","section":"ADDRESS","dataType":"TEXT","defaultValue":"Unsaved",
                         "sensitive":false,"retired":false,"required":false,"sortOrder":0}
                        """.formatted(i, i)).andExpect(status().isCreated());
            }
            before = stats.getPrepareStatementCount();
            getJson(deleter, student + "/preview").andExpect(content().string(containsString("Area 3")))
                    .andExpect(content().string(not(containsString("Unsaved"))));
            assertEquals(baseline, stats.getPrepareStatementCount() - before);
        } finally {
            stats.setStatisticsEnabled(enabled);
        }
        jdbc.update("UPDATE organizations SET status='SUSPENDED' WHERE id=?", schoolA.id());
        getJson(deleter, student + "/preview").andExpect(status().isOk());
    }

    @Test
    void downloadsShareOneLimitButPreviewAndOtherUsersDoNot() throws Exception {
        for (int i = 0; i < 5; i++) pdf(viewer, i % 2 == 0 ? "/emergency-card" : "/download");
        getJson(viewer, student + "/download").andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
        getJson(viewer, student + "/preview").andExpect(status().isOk());
        pdf(manager, "/emergency-card");
        assertEquals(2, logs("DOWNLOAD"));
        assertEquals(4, logs("EMERGENCY_CARD"));
    }
}
