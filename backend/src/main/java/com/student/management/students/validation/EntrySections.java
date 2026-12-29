package com.student.management.students.validation;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.ForbiddenException;
import com.student.management.iam.api.PermissionChecker;
import com.student.management.students.dto.request.*;
import com.student.management.students.dto.request.ProfileRequest.*;
import com.student.management.students.security.*;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

public final class EntrySections {
    private EntrySections() {}

    public static Map<StudentSection, Data> parse(EntryRequest.Draft draft, PermissionChecker perm, ObjectMapper json) {
        var allowed = SectionPermissionPolicy.updatableSections(SectionPermissionPolicy.heldBy(perm));
        var result = new EnumMap<StudentSection, Data>(StudentSection.class);
        draft.sections().forEach((path, input) -> {
            var section = Arrays.stream(StudentSection.values()).filter(s -> s.path().equals(path)).findFirst()
                    .orElseThrow(() -> new BadRequestException("Unknown section."));
            if (!allowed.contains(section)) throw denied();
            var data = parse(section, input.data(), json);
            if (data instanceof Personal p) {
                if (p.firstName() != null || p.middleName() != null || p.lastName() != null || p.singleName() != null
                        || p.dateOfBirth() != null || p.gender() != null) throw new BadRequestException("Use the student details for identity fields.");
                if (p.governmentId() != null && p.governmentId().value() != null && !Boolean.TRUE.equals(value(p.governmentIdConsent()))) {
                    throw new BadRequestException("Consent required for government ID.");
                }
            }
            if (data instanceof Health h) {
                if (h.counsellingNote() != null && !perm.has(StudentPermissions.COUNSELLING)) throw denied();
                if (!Boolean.TRUE.equals(value(h.emergencyTreatmentConsent())) &&
                        (input.data().keySet().stream().anyMatch(k -> !k.equals("emergencyTreatmentConsent"))
                        || input.customValues() != null && !input.customValues().isEmpty())) {
                    throw new BadRequestException("Consent required for health details.");
                }
            }
            if (data instanceof Family family && value(family.parents()) != null) {
                for (var contact : family.parents().value()) {
                    if (contact == null) throw new BadRequestException("Enter contact details.");
                    if (contact.custodyNote() != null && !perm.has("rbac:manage")) throw denied();
                }
            }
            result.put(section, data);
        });
        return result;
    }

    public static void checkPrimary(Data data, CreateStudentRequest.ParentContact primary) {
        if (!(data instanceof Family family) || value(family.parents()) == null) return;
        boolean found = family.parents().value().stream().anyMatch(c -> Boolean.TRUE.equals(value(c.primary()))
                && primary.relationship() == value(c.relationship()) && primary.fullName().equals(value(c.fullName()))
                && primary.mobile().equals(value(c.mobile())));
        if (!found) throw new BadRequestException("Check the main contact before saving.");
    }

    private static <T> T value(Patch<T> patch) { return patch == null ? null : patch.value(); }

    private static ForbiddenException denied() { return new ForbiddenException("Draft section access required."); }

    private static Data parse(StudentSection section, Map<String, Object> input, ObjectMapper json) {
        Class<? extends Data> type = switch (section) {
            case PERSONAL -> Personal.class;
            case ADDRESS -> Address.class;
            case PARENTS -> Family.class;
            case PREVIOUS -> Previous.class;
            case HEALTH -> Health.class;
            case DOCUMENTS -> Documents.class;
            case CUSTOM -> Custom.class;
        };
        try {
            return json.convertValue(input, type);
        } catch (IllegalArgumentException | tools.jackson.core.JacksonException ex) {
            throw new BadRequestException("Invalid fields in " + section.path() + ".");
        }
    }
}
