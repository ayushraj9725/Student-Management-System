package com.student.management.students.controller;

import com.student.management.applications.security.RequiresApplication;
import com.student.management.students.service.StudentReportService;
import com.student.management.students.service.StudentReportService.Output;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/students/{id}")
@RequiresApplication("STUDENT_MANAGEMENT")
@PreAuthorize("@perm.has('student:export')")
@RequiredArgsConstructor
public class StudentReportController {
    private final StudentReportService reports;

    @GetMapping("/preview")
    public void preview(@PathVariable String slug, @PathVariable Long id, @RequestParam(required = false) String sections,
                        HttpServletResponse response) throws IOException {
        var bytes = reports.generate(slug, id, sections, Output.PREVIEW);
        response.setHeader("Content-Security-Policy", "sandbox; default-src 'none'; style-src 'unsafe-inline'; img-src data:");
        write(response, "text/html;charset=UTF-8", bytes);
    }

    @GetMapping("/download")
    public void download(@PathVariable String slug, @PathVariable Long id, @RequestParam(required = false) String sections,
                         HttpServletResponse response) throws IOException {
        pdf(response, "student-profile.pdf", reports.generate(slug, id, sections, Output.DOWNLOAD));
    }

    @GetMapping("/emergency-card")
    public void emergencyCard(@PathVariable String slug, @PathVariable Long id, HttpServletResponse response) throws IOException {
        pdf(response, "emergency-card.pdf", reports.generate(slug, id, null, Output.EMERGENCY_CARD));
    }

    private void pdf(HttpServletResponse response, String name, byte[] bytes) throws IOException {
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString());
        write(response, MediaType.APPLICATION_PDF_VALUE, bytes);
    }

    private void write(HttpServletResponse response, String type, byte[] bytes) throws IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setContentType(type);
        response.setContentLength(bytes.length);
        response.getOutputStream().write(bytes);
    }
}
