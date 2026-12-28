package com.student.management.students.controller;

import com.student.management.applications.security.RequiresApplication;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.CustomFieldRequest;
import com.student.management.students.dto.request.LookupRequest;
import com.student.management.students.dto.response.FieldResponse.Choice;
import com.student.management.students.dto.response.FieldResponse.Definition;
import com.student.management.students.security.StudentPermissions;
import com.student.management.students.service.CustomFieldService;
import com.student.management.students.service.LookupService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/students/settings")
@RequiresApplication("STUDENT_MANAGEMENT")
@RequiredArgsConstructor
public class FieldSettingsController {
    private final CustomFieldService fields;
    private final LookupService lookups;

    @GetMapping("/custom-fields")
    @PreAuthorize(StudentPermissions.CAN_MANAGE)
    public PageResponse<Definition> definitions(@PathVariable String slug, @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return fields.list(slug, page, size);
    }

    @PostMapping("/custom-fields")
    @PreAuthorize(StudentPermissions.CAN_MANAGE)
    @ResponseStatus(HttpStatus.CREATED)
    public Definition createField(@PathVariable String slug, @Valid @RequestBody CustomFieldRequest input) {
        return fields.create(slug, input);
    }

    @PutMapping("/custom-fields/{code}")
    @PreAuthorize(StudentPermissions.CAN_MANAGE)
    public Definition updateField(@PathVariable String slug, @PathVariable String code,
                                  @Valid @RequestBody CustomFieldRequest input) {
        return fields.update(slug, code, input);
    }

    @GetMapping("/lookups/{listCode}")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public PageResponse<Choice> choices(@PathVariable String slug, @PathVariable String listCode,
                                        @RequestParam(defaultValue = "false") boolean includeInactive,
                                        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return lookups.list(slug, listCode, includeInactive, page, size);
    }

    @PostMapping("/lookups/{listCode}")
    @PreAuthorize(StudentPermissions.CAN_MANAGE)
    @ResponseStatus(HttpStatus.CREATED)
    public Choice createChoice(@PathVariable String slug, @PathVariable String listCode,
                               @Valid @RequestBody LookupRequest input) {
        return lookups.create(slug, listCode, input);
    }

    @PutMapping("/lookups/{listCode}/{code}")
    @PreAuthorize(StudentPermissions.CAN_MANAGE)
    public Choice updateChoice(@PathVariable String slug, @PathVariable String listCode, @PathVariable String code,
                               @Valid @RequestBody LookupRequest input) {
        return lookups.update(slug, listCode, code, input);
    }
}
