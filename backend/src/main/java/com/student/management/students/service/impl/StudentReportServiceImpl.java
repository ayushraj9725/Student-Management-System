package com.student.management.students.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.shared.context.CallerContext;
import com.student.management.students.api.ClassCatalog;
import com.student.management.students.mapper.ProfileMapper;
import com.student.management.students.report.PrintableProfile;
import com.student.management.students.report.ProfilePrintFields;
import com.student.management.students.report.ReportRenderer;
import com.student.management.students.repository.*;
import com.student.management.students.security.*;
import com.student.management.students.service.*;
import com.student.management.students.util.StudentWriteLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.util.*;

import static com.student.management.students.security.StudentSection.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class StudentReportServiceImpl implements StudentReportService {
    private final PermissionChecker perm;
    private final StudentDirectoryService directory;
    private final ClassCatalog standards;
    private final FamilySectionService family;
    private final StudentDocumentService documents;
    private final DocumentTransferService transfer;
    private final PersonalDetailsRepository personal;
    private final AddressDetailsRepository addresses;
    private final EmergencyContactRepository emergencies;
    private final PreviousInstitutionRepository previous;
    private final HealthDetailsRepository health;
    private final HealthMeasurementRepository measurements;
    private final CustomFieldValueRepository answers;
    private final StudentAccessLogRepository access;
    private final ProfileMapper mapper;
    private final ReportDownloadLimit downloads = new ReportDownloadLimit(System::nanoTime);

    /** One snapshot for permissions, profile and audit. A rendering failure rolls back all disclosures. */
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public byte[] generate(String slug, Long id, String sections, Output output) {
        var caller = CallerContext.require(slug, false);
        if (!perm.has("student:export")) throw new ForbiddenException("Student export permission is required.");
        boolean card = output == Output.EMERGENCY_CARD;
        var allowed = selection(sections, card);
        var student = directory.requireStudent(caller, id);
        if (output != Output.PREVIEW) downloads.acquire(caller);
        var org = caller.organizationId();
        var now = ZonedDateTime.now();
        boolean reveal = perm.has("student:reveal");
        var out = new PrintableProfile(student.getFullName(), card, reveal, (section, code) ->
                access.save(mapper.access(caller, id, "REVEAL", section, code, now)));
        List<CustomFieldValueRepository.Entry> custom = List.of();
        if (!card) {
            out.field("Student ID", student.getStudentCode());
            out.field("Admission number", student.getAdmissionNumber());
            out.field("Class", standards.names(org, List.of(student.getStandardId())).get(student.getStandardId()));
            out.field("Status", student.getStatus());
            custom = answers.reportEntries(org, id, allowed.stream().map(StudentSection::fieldSection).toList());
        }
        for (var section : allowed) {
            out.section(section, card);
            switch (section) {
                case PERSONAL -> {
                    var p = personal.findByOrganizationIdAndStudentId(org, id);
                    if (p.getPhotoDocumentId() != null) out.photo(transfer.reportPhoto(caller, id, p.getPhotoDocumentId(), reveal));
                    out.sensitive("Blood group", "bloodGroup", p.getBloodGroup());
                    if (!card) ProfilePrintFields.personal(out, student, p);
                }
                case ADDRESS -> ProfilePrintFields.address(out, addresses.withPrimaryContact(org, id));
                case PARENTS -> {
                    if (card) ProfilePrintFields.emergency(out, emergencies.findByOrganizationIdAndStudentId(org, id));
                    else ProfilePrintFields.family(out, family.read(student), perm.has("rbac:manage"));
                }
                case PREVIOUS -> ProfilePrintFields.previous(out, previous.findByOrganizationIdAndStudentId(org, id));
                case DOCUMENTS -> {
                    for (var item : documents.checklist(slug, id).items()) {
                        out.field(item.type().name(), item.status());
                        if (item.file() == null) continue;
                        out.field("Document number", item.file().documentNumber());
                        out.field("Issued", item.file().issueDate());
                        out.field("Expires", item.file().expiryDate());
                    }
                }
                case HEALTH -> {
                    var h = health.findByOrganizationIdAndStudentId(org, id);
                    out.sensitive("Allergies", "allergies", h.getAllergies());
                    if (!card) {
                        ProfilePrintFields.health(out, h, perm.has(StudentPermissions.COUNSELLING));
                        measurements.history(org, id, PageRequest.of(0, 1)).forEach(m -> {
                            out.sensitive("Last measured", "measuredOn", m.getMeasuredOn());
                            out.sensitive("Height (cm)", "heightCm", m.getHeightCm());
                            out.sensitive("Weight (kg)", "weightKg", m.getWeightKg());
                        });
                    }
                }
                case CUSTOM -> { }
            }
            for (var entry : custom) {
                var field = entry.field();
                if (!field.getSection().equals(section.fieldSection())) continue;
                String value = entry.answer() == null ? null : entry.answer().getFieldValue();
                if (value == null) out.field(field.getLabel(), "Not recorded");
                else if (field.isSensitive() || section == HEALTH) out.sensitive(field.getLabel(), "custom." + field.getCode(), value);
                else out.field(field.getLabel(), value);
            }
        }
        String html = out.html();
        byte[] bytes = output == Output.PREVIEW ? html.getBytes(StandardCharsets.UTF_8) : ReportRenderer.pdf(html);
        access.save(mapper.access(caller, id, output.name(), null, null, now));
        StudentWriteLog.afterCommit(() -> log.info("operation=student_report outcome=success organizationId={} userId={} studentId={} output={}",
                org, caller.userId(), id, output));
        return bytes;
    }

    private Set<StudentSection> selection(String sections, boolean card) {
        var allowed = SectionPermissionPolicy.readableSections(SectionPermissionPolicy.heldBy(perm));
        if (card) allowed.retainAll(EnumSet.of(PERSONAL, PARENTS, HEALTH));
        else if (sections != null) {
            var requested = EnumSet.noneOf(StudentSection.class);
            for (String token : sections.split(",", -1)) {
                String path = token.strip();
                requested.add(Arrays.stream(values()).filter(s -> s.path().equals(path) || s.code().equals(path))
                        .findFirst().orElseThrow(() -> new BadRequestException("Invalid profile section.")));
            }
            allowed.retainAll(requested);
        }
        if (allowed.isEmpty()) throw new ForbiddenException("No permitted sections to export.");
        return allowed;
    }
}
