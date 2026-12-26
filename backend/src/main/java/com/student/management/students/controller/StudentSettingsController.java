package com.student.management.students.controller;

import com.student.management.applications.security.RequiresApplication;
import com.student.management.students.dto.request.StandardRequest;
import com.student.management.students.dto.response.StandardResponse;
import com.student.management.students.security.StudentPermissions;
import com.student.management.students.service.StandardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/students/settings")
@RequiresApplication("STUDENT_MANAGEMENT")
@RequiredArgsConstructor
public class StudentSettingsController {

    private final StandardService standardService;

    /** The Add Student form needs this list, so anyone with a student permission can read it. */
    @GetMapping("/standards")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public List<StandardResponse> standards(@PathVariable String slug) {
        return standardService.list(slug);
    }

    @PostMapping("/standards")
    @PreAuthorize(StudentPermissions.CAN_MANAGE)
    public ResponseEntity<StandardResponse> createStandard(@PathVariable String slug,
                                                           @Valid @RequestBody StandardRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(standardService.create(slug, request));
    }

    @PutMapping("/standards/{id}")
    @PreAuthorize(StudentPermissions.CAN_MANAGE)
    public StandardResponse updateStandard(@PathVariable String slug, @PathVariable Long id,
                                           @Valid @RequestBody StandardRequest request) {
        return standardService.update(slug, id, request);
    }
}