package com.student.management.students.api;

import com.jayway.jsonpath.JsonPath;
import com.student.management.platform.api.OrganizationDirectory;
import com.student.management.students.job.StudentRetentionJob;
import com.student.management.students.service.StudentRetentionService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.Executors;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StudentDocumentApiTest extends StudentApiTestBase {
    @TempDir static Path root;
    @Autowired PlatformTransactionManager transactions;
    @Autowired StudentDirectoryApi directory;
    private Long id;
    private String student, docs, policy;
    private Number photo, birth, sensitive;
    private byte[] png;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:student_documents;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;MODE=MySQL");
        registry.add("storage.documents.root", () -> root.toString());
    }

    @BeforeEach
    void prepare() throws Exception {
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        id = createStudent(registrar, schoolA.slug(), studentBody("Ravi", "Singh", "2016-05-12", "9876543210", cls, null, null));
        student = base + "/" + id;
        docs = student + "/documents";
        policy = base + "/settings/document-policy";
        String list = body(getJson(registrar, docs).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1)));
        photo = JsonPath.read(list, "$.items[0].type.id");
        birth = JsonPath.read(list, "$.items[1].type.id");
        sensitive = JsonPath.read(list, "$.items[5].type.id");
        png = image("png");
    }

    private byte[] image(String format) throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), format, output);
        return output.toByteArray();
    }

    private byte[] pdf() throws Exception {
        try (var pdf = new PDDocument(); var output = new ByteArrayOutputStream()) {
            pdf.addPage(new PDPage());
            pdf.save(output);
            return output.toByteArray();
        }
    }

    private ResultActions upload(String token, Number type, int version, String name, byte[] bytes) throws Exception {
        return mvc.perform(multipart(docs + "/" + type + "/files")
                .file(new MockMultipartFile("file", name, "application/octet-stream", bytes))
                .param("version", String.valueOf(version)).param("documentNumber", "ABC-1")
                .param("issueDate", "2022-01-01").param("expiryDate", LocalDate.now().toString()).header("Authorization", token));
    }

    private String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    private String document(String json) {
        return docs + "/" + (Number) JsonPath.read(json, "$.documentId");
    }

    private ResultActions verify(String token, String doc, int version) throws Exception {
        return putJson(token, doc + "/status", "{\"version\":" + version + ",\"status\":\"VERIFIED\"}");
    }

    @Test
    void stageAndPublishPrivateDraftPhoto() throws Exception {
        String draft = base + "/drafts/" + java.util.UUID.randomUUID();
        Long cls = standardId(registrar, schoolA.slug(), "Class 5");
        String entry = studentBody("Anu", "Rao", "2016-04-01", "9876500000", cls, null, null);
        putJson(registrar, draft, "{\"student\":" + entry + ",\"step\":\"documents\",\"sections\":{},\"saved\":[]}")
                .andExpect(status().isOk());
        String path = draft + "/files/" + photo;
        mvc.perform(multipart(path).file(new MockMultipartFile("file", "face.png", "image/png", png))
                .param("version", "0").header("Authorization", registrar)).andExpect(status().isOk())
                .andExpect(jsonPath("$.files[0].fileName").value("face.png")).andExpect(jsonPath("$.files[0].key").doesNotExist());
        mvc.perform(multipart(path).file(new MockMultipartFile("file", "wrong.pdf", "application/pdf", pdf()))
                .param("version", "1").header("Authorization", registrar)).andExpect(status().isBadRequest());
        String result = body(postJson(registrar, draft + "/submit", "{\"version\":1}").andExpect(status().isOk()));
        Number created = JsonPath.read(result, "$.id");
        getJson(registrar, base + "/" + created + "/documents").andExpect(jsonPath("$.items[0].file.fileName").value("face.png"));
    }

    @Test
    void checksContentAndInclusiveTwoMegabyteLimit() throws Exception {
        int limit = 2 * 1024 * 1024;
        upload(registrar, birth, 1, "proof.pdf", new byte[limit + 1]).andExpect(status().is(413));
        upload(registrar, birth, 1, "proof.pdf", "%PDF-1.7\ninvalid%%EOF".getBytes()).andExpect(status().isBadRequest());
        upload(registrar, birth, 1, "proof.png", new byte[0]).andExpect(status().isBadRequest());
        upload(registrar, birth, 1, "proof.jpg", png).andExpect(status().isBadRequest());
        upload(registrar, birth, 1, "proof.exe", png).andExpect(status().isBadRequest());
        upload(registrar, birth, 1, "proof.png", "MZ-not-an-image".getBytes()).andExpect(status().isBadRequest());
        upload(registrar, birth, 1, "../proof.png", png).andExpect(status().isBadRequest());
        byte[] original = pdf();
        String text = new String(original, java.nio.charset.StandardCharsets.ISO_8859_1);
        int split = text.lastIndexOf("startxref");
        byte[] full = Arrays.copyOf(original, limit);
        Arrays.fill(full, split, limit, (byte) ' ');
        System.arraycopy(original, split, full, limit - original.length + split, original.length - split);
        upload(registrar, birth, 1, "proof.PDF", full).andExpect(status().isCreated())
                .andExpect(jsonPath("$.file.contentType").value("application/pdf")).andExpect(jsonPath("$.file.sizeBytes").value(limit));
        getJson(manager, policy).andExpect(jsonPath("$.storageBytes").value(limit));
    }

    @Test
    void printablePhotoUsesOnlyTheCurrentPermittedImage() throws Exception {
        access.grant(schoolA, schoolA.activeWithEmail().get(4), "student:export", "student:read");
        access.grant(schoolA, schoolA.activeWithEmail().get(2), "student:export", "student:parents:read");
        upload(registrar, photo, 1, "portrait.png", png).andExpect(status().isCreated());
        String html = body(getJson(deleter, student + "/preview").andExpect(status().isOk()));
        assertTrue(html.contains("data:image/png;base64,"));
        assertFalse(html.contains("portrait.png") || html.contains("org/" + schoolA.id() + "/student/"));
        assertFalse(body(getJson(viewer, student + "/preview").andExpect(status().isOk())).contains("<img"));
        var bytes = getJson(deleter, student + "/emergency-card").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var card = org.apache.pdfbox.Loader.loadPDF(bytes)) {
            assertTrue(card.getPage(0).getResources().getXObjectNames().iterator().hasNext());
        }
    }

    @Test
    void photoFlagSurvivesRenameAndOnlyAllowsImagesIncludingOnReplacement() throws Exception {
        putJson(manager, base + "/settings/document-types/" + photo, """
                {"version":0,"name":"Portrait","sensitive":false,"active":true,"sortOrder":1,"requirement":"M"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.studentPhoto").value(true));
        getJson(registrar, docs).andExpect(jsonPath("$.items[0].type.studentPhoto").value(true))
                .andExpect(jsonPath("$.items[1].type.studentPhoto").value(false));
        byte[] pdf = pdf();
        upload(registrar, photo, 1, "portrait.pdf", pdf).andExpect(status().isBadRequest());
        upload(registrar, photo, 1, "portrait.jpg", pdf).andExpect(status().isBadRequest());
        upload(registrar, photo, 1, "portrait.png", new byte[2 * 1024 * 1024 + 1]).andExpect(status().is(413));
        getJson(manager, policy).andExpect(jsonPath("$.storageBytes").value(0));
        String doc = document(body(upload(registrar, photo, 1, "portrait.JPEG", image("jpg"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.file.contentType").value("image/jpeg"))));
        upload(registrar, photo, 2, "portrait.pdf", pdf).andExpect(status().isBadRequest());
        getJson(registrar, doc + "/files").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].current").value(true));
        verify(registrar, doc, 2).andExpect(status().isOk());
    }

    @Test
    void legacyPdfPhotoCanBeRejectedButNotVerified() throws Exception {
        String doc = document(body(upload(registrar, photo, 1, "face.png", png).andExpect(status().isCreated())));
        jdbc.update("UPDATE sd_document_file SET content_type='application/pdf' WHERE organization_id=?", schoolA.id());
        verify(registrar, doc, 2).andExpect(status().isBadRequest());
        putJson(registrar, doc + "/status", "{\"version\":2,\"status\":\"REJECTED\",\"reason\":\"Image needed\"}")
                .andExpect(status().isOk());
    }

    @Test
    void retentionRetriesAllVersionsAfterCommitAndRevokesOldTickets(@Autowired StudentRetentionJob job,
              @Autowired OrganizationDirectory schools, @Autowired StudentRetentionService retention) throws Exception {
        var first = body(upload(registrar, photo, 1, "first.png", png).andExpect(status().isCreated()));
        String doc = document(first);
        String download = doc + "/files/" + (Number) JsonPath.read(first, "$.file.id");
        String link = JsonPath.read(body(getJson(registrar, download).andExpect(status().isOk())), "$.url");
        putJson(registrar, doc + "/status", "{\"version\":2,\"status\":\"REJECTED\",\"reason\":\"Blurred\"}").andExpect(status().isOk());
        upload(registrar, photo, 3, "next.png", png).andExpect(status().isCreated());
        jdbc.update("UPDATE sd_student SET status='PASSED_OUT',exit_date=? WHERE id=?", LocalDate.now().minusYears(4), id);
        var paths = jdbc.queryForList("SELECT storage_key FROM sd_document_file WHERE organization_id=?", String.class, schoolA.id())
                .stream().map(root::resolve).toList();
        assertEquals(2, paths.size());
        new TransactionTemplate(transactions).executeWithoutResult(tx -> {
            assertEquals(1, retention.pseudonymiseBatch(schoolA.id()));
            tx.setRollbackOnly();
        });
        assertTrue(paths.stream().allMatch(Files::exists));
        getJson(registrar, link).andExpect(status().isOk()).andExpect(content().bytes(png));
        new StudentRetentionJob(schools, retention, Optional.empty()).run();
        getJson(registrar, link).andExpect(status().isNotFound());
        assertEquals(2, retention.pendingFiles(schoolA.id(), 0).size());
        assertTrue(paths.stream().allMatch(Files::exists));
        assertEquals(2, count("""
                SELECT COUNT(*) FROM sd_document_file WHERE organization_id=? AND file_name='Removed' AND NOT is_current
                AND document_number IS NULL AND rejection_reason IS NULL AND checksum='Removed'
                """, schoolA.id()));
        job.run();
        job.run();
        assertTrue(paths.stream().noneMatch(Files::exists));
        assertTrue(retention.pendingFiles(schoolA.id(), 0).isEmpty());
        getJson(manager, policy).andExpect(jsonPath("$.storageBytes").value(0));
    }

    @Test
    void rejectionAndReplacementPreservePriorFilesAndAudit() throws Exception {
        var first = body(upload(registrar, photo, 1, "face.png", png).andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(2)).andExpect(jsonPath("$.file.status").value("UPLOADED"))
                .andExpect(jsonPath("$.file.documentNumber").value("ABC-1")).andExpect(jsonPath("$.file.storageKey").doesNotExist()));
        String doc = document(first);
        putJson(registrar, doc + "/status", "{\"version\":2,\"status\":\"REJECTED\",\"reason\":\" \"}").andExpect(status().isBadRequest());
        verify(deleter, doc, 2).andExpect(status().isForbidden());
        verify(registrar, doc, 1).andExpect(status().isConflict());
        putJson(registrar, doc + "/status", "{\"version\":2,\"status\":\"REJECTED\",\"reason\":\"Blurred\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3));
        verify(registrar, doc, 3).andExpect(status().isBadRequest());
        assertTrue(directory.findRegistrationState(schoolA.id(), id).orElseThrow().missingItems().contains("Photo: rejected"));
        byte[] jpg = image("jpg");
        var replacement = body(upload(registrar, photo, 3, "new.jpg", jpg).andExpect(status().isCreated())
                .andExpect(jsonPath("$.file.rejectionReason").doesNotExist()));
        verify(registrar, doc, 4).andExpect(status().isOk()).andExpect(jsonPath("$.file.reviewedAt").exists());
        getJson(registrar, doc + "/files").andExpect(jsonPath("$.content[0].current").value(true))
                .andExpect(jsonPath("$.content[0].status").value("VERIFIED")).andExpect(jsonPath("$.content[1].current").value(false))
                .andExpect(jsonPath("$.content[1].status").value("REJECTED")).andExpect(jsonPath("$.content[1].rejectionReason").value("Blurred"));
        getJson(registrar, doc + "/files?size=0").andExpect(status().isBadRequest());
        getJson(manager, policy).andExpect(jsonPath("$.storageBytes").value(png.length + jpg.length));
        getJson(registrarB, policy.replace(schoolA.slug(), schoolB.slug())).andExpect(jsonPath("$.storageBytes").value(0));
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.sections.documents.percent").value(50));
        getJson(registrar, student + "/sections/personal").andExpect(jsonPath("$.data.photoDocumentId").exists());
        assertEquals(4, count("SELECT COUNT(*) FROM sd_change_log WHERE student_id=? AND section='documents'", id));
        String download = doc + "/files/" + (Number) JsonPath.read(first, "$.file.id");
        String link = JsonPath.read(body(getJson(registrar, download).andExpect(status().isOk())), "$.url");
        String current = doc + "/files/" + (Number) JsonPath.read(replacement, "$.file.id");
        getJson(registrar, link.replace(download, current)).andExpect(status().isNotFound());
        getJson(registrar, link).andExpect(status().isOk()).andExpect(content().bytes(png));
    }

    @Test
    void sensitiveAccessRequiresRevealAndTicketsAreBoundToCallerSchoolFileAndTime() throws Exception {
        getJson(viewer, docs).andExpect(status().isForbidden());
        upload(registrar, sensitive, 1, "id.png", png).andExpect(status().isForbidden());
        access.grant(schoolA, schoolA.activeWithEmail().get(3), "student:documents:update", "student:reveal");
        access.grant(schoolA, schoolA.activeWithEmail().get(4), "student:reveal");
        String first = body(upload(plain, sensitive, 1, "id.png", png).andExpect(status().isCreated()));
        String doc = document(first);
        String download = doc + "/files/" + (Number) JsonPath.read(first, "$.file.id");
        getJson(registrar, docs).andExpect(jsonPath("$.items[5].file").doesNotExist());
        getJson(plain, docs).andExpect(jsonPath("$.items[5].file.documentNumber").value("ABC-1"));
        assertEquals(1, count("SELECT COUNT(*) FROM sd_access_log WHERE student_id=? AND action='DOCUMENT_REVEAL'", id));
        getJson(plain, doc + "/files").andExpect(status().isOk()).andExpect(jsonPath("$.content[0].documentNumber").value("ABC-1"));
        assertEquals(2, count("SELECT COUNT(*) FROM sd_access_log WHERE student_id=? AND action='DOCUMENT_REVEAL'", id));
        putJson(manager, base + "/settings/document-types/" + sensitive, """
                {"version":0,"name":"Parent ID proof","sensitive":false,"active":true,"sortOrder":6,"requirement":"O"}
                """).andExpect(status().isBadRequest());
        getJson(registrar, doc + "/files").andExpect(status().isForbidden());
        getJson(registrar, download).andExpect(status().isForbidden());
        getJson(registrarB, download.replace(schoolA.slug(), schoolB.slug())).andExpect(status().isNotFound());
        String link = JsonPath.read(body(getJson(plain, download).andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").exists())), "$.url");
        getJson(registrar, link).andExpect(status().isForbidden());
        getJson(deleter, link).andExpect(status().isNotFound());
        getJson(plain, link + "0").andExpect(status().isNotFound());
        getJson(plain, link).andExpect(status().isOk()).andExpect(content().bytes(png))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
        jdbc.update("UPDATE sd_access_log SET accessed_at=DATEADD('MINUTE', -5, CURRENT_TIMESTAMP) WHERE student_id=? AND action='DOCUMENT_LINK'", id);
        getJson(plain, link).andExpect(status().isNotFound());
        assertEquals(1, count("SELECT COUNT(*) FROM sd_access_log WHERE student_id=? AND action='DOCUMENT_DOWNLOAD'", id));
    }

    @Test
    void separateReviewerAndLiveExpiryAffectDirectoryHeaderAndRegistration() throws Exception {
        access.grant(schoolA, schoolA.activeWithEmail().get(3), "student:documents:update");
        getJson(manager, policy).andExpect(jsonPath("$.separateReviewer").value(false));
        String rule = "{\"version\":0,\"separateReviewer\":true}";
        putJson(manager, policy, rule).andExpect(status().isOk());
        putJson(manager, policy, rule).andExpect(status().isConflict());
        String doc = document(body(upload(registrar, birth, 1, "birth.pdf", pdf()).andExpect(status().isCreated())));
        verify(registrar, doc, 2).andExpect(status().isForbidden());
        verify(plain, doc, 2).andExpect(status().isOk());
        String second = document(body(upload(registrar, photo, 3, "face.png", png).andExpect(status().isCreated())));
        verify(plain, second, 4).andExpect(status().isOk());
        getJson(registrar, student).andExpect(jsonPath("$.completionPercent").value(59));
        getJson(registrar, student + "/completion").andExpect(jsonPath("$.sections.documents.percent").value(100));
        jdbc.update("UPDATE sd_student_document SET expiry_date=? WHERE student_id=?", LocalDate.now().minusDays(1), id);
        jdbc.update("UPDATE sd_document_file SET expiry_date=? WHERE organization_id=?", LocalDate.now().minusDays(1), schoolA.id());
        getJson(registrar, docs).andExpect(jsonPath("$.items[1].status").value("EXPIRED"));
        getJson(registrar, student).andExpect(jsonPath("$.completionPercent").value(43));
        getJson(registrar, base + "?q=Ravi").andExpect(jsonPath("$.content[0].completionPercent").value(43));
        var state = directory.findRegistrationState(schoolA.id(), id).orElseThrow();
        assertFalse(state.readyForRegistration());
        assertTrue(state.missingItems().contains("Birth certificate: expired"));
    }

    @Test
    void invalidMetadataSchoolIsolationAndSuspensionPreventWrites() throws Exception {
        mvc.perform(multipart(docs + "/" + birth + "/files").file(new MockMultipartFile("file", "a.png", "image/png", png))
                .param("version", "1").param("issueDate", "2023-01-01").param("expiryDate", "2022-01-01")
                .header("Authorization", registrar)).andExpect(status().isBadRequest());
        mvc.perform(multipart(docs + "/" + birth + "/files").param("version", "1").header("Authorization", registrar))
                .andExpect(status().isBadRequest());
        getJson(registrarB, docs.replace(schoolA.slug(), schoolB.slug())).andExpect(status().isNotFound());
        getJson(registrarNoApp, docs.replace(schoolA.slug(), noStudentApp.slug())).andExpect(status().isForbidden());
        jdbc.update("UPDATE organizations SET status='SUSPENDED' WHERE id=?", schoolA.id());
        upload(registrar, photo, 1, "face.png", png).andExpect(status().isForbidden());
        putJson(manager, policy, "{\"version\":0,\"separateReviewer\":true}").andExpect(status().isForbidden());
        getJson(manager, policy).andExpect(jsonPath("$.storageBytes").value(0));
    }

    @Test
    void rollbackDiscardsOnlyNewBytesAndConcurrentEditsHaveOneWinner() throws Exception {
        new TransactionTemplate(transactions).executeWithoutResult(tx -> {
            try {
                upload(registrar, photo, 1, "face.png", png).andExpect(status().isCreated());
            } catch (Exception ex) {
                throw new AssertionError(ex);
            }
            tx.setRollbackOnly();
        });
        Path folder = root.resolve("org/" + schoolA.id());
        try (var paths = Files.walk(folder)) {
            assertEquals(0, paths.filter(Files::isRegularFile).count());
        }
        getJson(manager, policy).andExpect(jsonPath("$.storageBytes").value(0));
        try (var pool = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Integer> send = () -> upload(registrar, photo, 1, "face.png", png).andReturn().getResponse().getStatus();
            var a = pool.submit(send);
            var b = pool.submit(send);
            assertThatStatuses(a.get(), b.get());
        }
        getJson(manager, policy).andExpect(jsonPath("$.storageBytes").value(png.length));
    }

    private void assertThatStatuses(int a, int b) {
        assertArrayEquals(new int[]{201, 409}, java.util.stream.IntStream.of(a, b).sorted().toArray());
    }
}
