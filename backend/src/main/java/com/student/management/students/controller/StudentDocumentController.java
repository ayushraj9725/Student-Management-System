package com.student.management.students.controller;

import com.student.management.applications.security.RequiresApplication;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.DocumentRequest.Review;
import com.student.management.students.dto.request.DocumentRequest.Upload;
import com.student.management.students.dto.response.DocumentResponse.*;
import com.student.management.students.security.StudentPermissions;
import com.student.management.students.service.StudentDocumentService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/students/{id}/documents")
@RequiresApplication("STUDENT_MANAGEMENT")
@PreAuthorize(StudentPermissions.CAN_VIEW)
@RequiredArgsConstructor
public class StudentDocumentController {
    private final StudentDocumentService service;

    @GetMapping
    public Checklist checklist(@PathVariable String slug, @PathVariable Long id) {
        return service.checklist(slug, id);
    }

    @PostMapping(value = "/{typeId}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Change upload(@PathVariable String slug, @PathVariable Long id, @PathVariable Long typeId,
                         @Valid @ModelAttribute Upload input) {
        return service.upload(slug, id, typeId, input);
    }

    @PutMapping("/{docId}/status")
    public Change review(@PathVariable String slug, @PathVariable Long id, @PathVariable Long docId,
                         @Valid @RequestBody Review input) {
        return service.review(slug, id, docId, input);
    }

    @GetMapping("/{docId}/files")
    public PageResponse<FileVersion> versions(@PathVariable String slug, @PathVariable Long id, @PathVariable Long docId,
                                              @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.versions(slug, id, docId, page, size);
    }

    @GetMapping("/{docId}/files/{fileId}")
    public ResponseEntity<Link> link(@PathVariable String slug, @PathVariable Long id, @PathVariable Long docId,
                                     @PathVariable Long fileId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.link(slug, id, docId, fileId));
    }

    @GetMapping("/{docId}/files/{fileId}/content")
    public void download(@PathVariable String slug, @PathVariable Long id, @PathVariable Long docId,
                         @PathVariable Long fileId, @RequestParam(required = false) String ticket,
                         HttpServletResponse response) throws IOException {
        var file = service.download(slug, id, docId, fileId, ticket);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8).build().toString());
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setContentType(file.contentType());
        response.setContentLength(file.bytes().length);
        response.getOutputStream().write(file.bytes());
    }
}
