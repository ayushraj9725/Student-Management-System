package com.student.management.students.controller;

import com.student.management.applications.security.RequiresApplication;
import com.student.management.shared.dto.PageResponse;
import com.student.management.students.dto.request.DocumentRequest.Upload;
import com.student.management.students.dto.request.EntryRequest;
import com.student.management.students.dto.response.EntryResponse.*;
import com.student.management.students.dto.response.StudentResponse;
import com.student.management.students.security.StudentPermissions;
import com.student.management.students.service.EntryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("${api.prefix:/api/v1}/{slug}/students/drafts")
@RequiresApplication("STUDENT_MANAGEMENT")
@PreAuthorize(StudentPermissions.CAN_CREATE)
@RequiredArgsConstructor
public class EntryController {
    private final EntryService entries;

    @GetMapping("/options")
    public Options options(@PathVariable String slug) { return entries.options(slug); }

    @GetMapping
    public PageResponse<Summary> list(@PathVariable String slug, @RequestParam(defaultValue = "0") int page) {
        return entries.list(slug, page);
    }

    @GetMapping("/{reference}")
    public Draft read(@PathVariable String slug, @PathVariable UUID reference) {
        return entries.read(slug, reference);
    }

    @PutMapping("/{reference}")
    public Draft save(@PathVariable String slug, @PathVariable UUID reference, @Valid @RequestBody EntryRequest.Draft input) {
        return entries.save(slug, reference, input);
    }

    @PostMapping(value = "/{reference}/files/{typeId}", consumes = "multipart/form-data")
    public Draft attach(@PathVariable String slug, @PathVariable UUID reference, @PathVariable Long typeId,
                        @Valid @ModelAttribute Upload input) {
        return entries.attach(slug, reference, typeId, input);
    }

    @DeleteMapping("/{reference}/files/{typeId}")
    public Draft remove(@PathVariable String slug, @PathVariable UUID reference, @PathVariable Long typeId,
                        @RequestParam Long version) {
        return entries.remove(slug, reference, typeId, version);
    }

    @DeleteMapping("/{reference}")
    public void discard(@PathVariable String slug, @PathVariable UUID reference, @RequestParam Long version) {
        entries.discard(slug, reference, version);
    }

    @PostMapping("/{reference}/submit")
    public StudentResponse submit(@PathVariable String slug, @PathVariable UUID reference,
                                  @Valid @RequestBody EntryRequest.Confirm input) {
        return entries.submit(slug, reference, input);
    }
}
