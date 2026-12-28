package com.student.management.students.controller;

import com.student.management.applications.security.RequiresApplication;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.ProfileRequest;
import com.student.management.students.dto.request.ProfileRequest.Edit;
import com.student.management.students.dto.request.RevealRequest;
import com.student.management.students.dto.response.RevealedField;
import com.student.management.students.dto.response.StudentProfile.*;
import com.student.management.students.security.StudentPermissions;
import com.student.management.students.service.StudentProfileService;
import com.student.management.students.service.StudentRevealService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/students/{id}")
@RequiresApplication("STUDENT_MANAGEMENT")
@RequiredArgsConstructor
public class StudentProfileController {
    private final StudentProfileService profiles;
    private final StudentRevealService reveals;

    @PostMapping("/reveal")
    @PreAuthorize("@perm.has('student:reveal')")
    public RevealedField reveal(@PathVariable String slug, @PathVariable Long id,
                                @Valid @RequestBody RevealRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "private, no-store");
        return reveals.reveal(slug, id, request);
    }

    @GetMapping("/sections/{section}")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public Section section(@PathVariable String slug, @PathVariable Long id, @PathVariable String section) {
        return profiles.read(slug, id, section);
    }

    @PutMapping("/sections/personal")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public Section personal(@PathVariable String slug, @PathVariable Long id,
                            @Valid @RequestBody Edit<ProfileRequest.Personal> request) {
        return profiles.save(slug, id, request);
    }

    @PutMapping("/sections/address")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public Section address(@PathVariable String slug, @PathVariable Long id,
                           @Valid @RequestBody Edit<ProfileRequest.Address> request) {
        return profiles.save(slug, id, request);
    }

    @PutMapping("/sections/parents")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public Section parents(@PathVariable String slug, @PathVariable Long id,
                           @Valid @RequestBody Edit<ProfileRequest.Family> request) {
        return profiles.save(slug, id, request);
    }

    @PutMapping("/sections/previous-institution")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public Section previous(@PathVariable String slug, @PathVariable Long id,
                            @Valid @RequestBody Edit<ProfileRequest.Previous> request) {
        return profiles.save(slug, id, request);
    }

    @PutMapping("/sections/documents")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public Section documents(@PathVariable String slug, @PathVariable Long id,
                             @Valid @RequestBody Edit<ProfileRequest.Documents> request) {
        return profiles.save(slug, id, request);
    }

    @PutMapping("/sections/custom")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public Section custom(@PathVariable String slug, @PathVariable Long id,
                          @Valid @RequestBody Edit<ProfileRequest.Custom> request) {
        return profiles.save(slug, id, request);
    }

    @PutMapping("/sections/health")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public Section health(@PathVariable String slug, @PathVariable Long id,
                          @Valid @RequestBody Edit<ProfileRequest.Health> request) {
        return profiles.save(slug, id, request);
    }

    @GetMapping("/sections/health/measurements")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public PageResponse<Measurement> measurements(@PathVariable String slug, @PathVariable Long id,
                                                  @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return profiles.measurements(slug, id, page, size);
    }

    @PutMapping("/sections/{section}")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public void unknownSection() {
        throw new com.student.management.exception.ResourceNotFoundException("Section not found.");
    }

    @GetMapping("/completion")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public Completion completion(@PathVariable String slug, @PathVariable Long id) {
        return profiles.completion(slug, id);
    }

    @GetMapping("/history")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public PageResponse<Change> history(@PathVariable String slug, @PathVariable Long id,
                                        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return profiles.history(slug, id, page, size);
    }

    @GetMapping("/siblings")
    @PreAuthorize(StudentPermissions.CAN_VIEW)
    public PageResponse<Sibling> siblings(@PathVariable String slug, @PathVariable Long id,
                                          @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return profiles.siblings(slug, id, page, size);
    }
}
