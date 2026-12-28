package com.student.management.students.controller;

import com.student.management.applications.security.RequiresApplication;
import com.student.management.students.dto.request.DocumentRequest;
import com.student.management.students.dto.response.DocumentResponse.Policy;
import com.student.management.students.dto.response.DocumentResponse.Type;
import com.student.management.students.security.StudentPermissions;
import com.student.management.students.service.DocumentTypeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/students/settings")
@RequiresApplication("STUDENT_MANAGEMENT")
@PreAuthorize(StudentPermissions.CAN_MANAGE)
@RequiredArgsConstructor
public class DocumentTypeController {
    private final DocumentTypeService service;

    @GetMapping("/document-types")
    public List<Type> list(@PathVariable String slug) {
        return service.list(slug);
    }

    @PostMapping("/document-types")
    @ResponseStatus(HttpStatus.CREATED)
    public Type create(@PathVariable String slug, @Valid @RequestBody DocumentRequest.Type input) {
        return service.create(slug, input);
    }

    @PutMapping("/document-types/{id}")
    public Type update(@PathVariable String slug, @PathVariable Long id, @Valid @RequestBody DocumentRequest.Type input) {
        return service.update(slug, id, input);
    }

    @GetMapping("/document-policy")
    public Policy policy(@PathVariable String slug) {
        return service.policy(slug);
    }

    @PutMapping("/document-policy")
    public Policy updatePolicy(@PathVariable String slug, @Valid @RequestBody DocumentRequest.Policy input) {
        return service.updatePolicy(slug, input);
    }
}
