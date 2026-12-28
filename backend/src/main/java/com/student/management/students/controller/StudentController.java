package com.student.management.students.controller;

import com.student.management.applications.security.RequiresApplication;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.ChangeStatusRequest;
import com.student.management.students.dto.request.CreateStudentRequest;
import com.student.management.students.dto.request.DuplicateCheckRequest;
import com.student.management.students.dto.response.CompletionRow;
import com.student.management.students.dto.response.DuplicateMatch;
import com.student.management.students.dto.response.StudentResponse;
import com.student.management.students.enums.StudentStatus;
import com.student.management.students.security.StudentPermissions;
import com.student.management.students.service.CompletionReportService;
import com.student.management.students.service.StudentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/students")
@RequiresApplication("STUDENT_MANAGEMENT")
@RequiredArgsConstructor
public class StudentController {

    private final StudentService studentService;
    private final CompletionReportService completionReports;

    @GetMapping("/completion-report")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public PageResponse<CompletionRow> completionReport(@PathVariable String slug,
                                                        @RequestParam(required = false) String section,
                                                        @RequestParam(required = false) Long standardId,
                                                        @RequestParam(required = false) StudentStatus status,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return completionReports.report(slug, section, standardId, status, page, size);
    }

    @PostMapping
    @PreAuthorize(StudentPermissions.CAN_CREATE)
    public ResponseEntity<StudentResponse> create(@PathVariable String slug,
                                                  @Valid @RequestBody CreateStudentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(studentService.create(slug, request));
    }

    @GetMapping
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public PageResponse<StudentResponse> search(@PathVariable String slug,
                                                @RequestParam(required = false) String q,
                                                @RequestParam(required = false) StudentStatus status,
                                                @RequestParam(required = false) Long standardId,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return studentService.search(slug, q, status, standardId, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public StudentResponse get(@PathVariable String slug, @PathVariable Long id) {
        return studentService.get(slug, id);
    }

    @PostMapping("/duplicate-check")
    @PreAuthorize(StudentPermissions.CAN_CREATE)
    public List<DuplicateMatch> duplicateCheck(@PathVariable String slug,
                                               @Valid @RequestBody DuplicateCheckRequest request) {
        return studentService.duplicateCheck(slug, request);
    }

    @PostMapping("/{id}/status")
    @PreAuthorize(StudentPermissions.CAN_CHANGE_STATUS)
    public StudentResponse changeStatus(@PathVariable String slug, @PathVariable Long id,
                                        @Valid @RequestBody ChangeStatusRequest request) {
        return studentService.changeStatus(slug, id, request);
    }
}