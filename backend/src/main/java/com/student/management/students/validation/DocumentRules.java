package com.student.management.students.validation;

import com.student.management.exception.BadRequestException;
import com.student.management.students.entity.StudentDocumentType;
import com.student.management.students.repository.StudentDocumentTypeRepository.Check;
import com.student.management.students.repository.StudentDocumentTypeRepository.Row;

import java.time.LocalDate;

public final class DocumentRules {
    private DocumentRules() {}

    public static void checkFileType(StudentDocumentType type, String contentType) {
        if (type.isStudentPhoto() && !"image/jpeg".equals(contentType) && !"image/png".equals(contentType)) {
            throw new BadRequestException("Upload a JPG or PNG student photo up to 2 MB.");
        }
    }

    public static boolean required(Row row) {
        var type = row.type();
        if (!type.isActive()) return false;
        if (!"C".equals(type.getRequirement())) return "M".equals(type.getRequirement());
        return switch (type.getConditionCode()) {
            case "PREVIOUS_SCHOOL" -> Boolean.FALSE.equals(row.firstTimeAdmission());
            case "CATEGORY_BENEFIT" -> Boolean.TRUE.equals(row.categoryBenefitClaimed());
            case null, default -> false;
        };
    }

    public static Check check(Row row, LocalDate today) {
        return new Check(row.type().getName(), required(row) ? "M" : "O",
                row.documentId() == null ? "PENDING" : status(row.status(), row.expiryDate(), today));
    }

    public static String status(String status, LocalDate expiry, LocalDate today) {
        return expiry != null && expiry.isBefore(today) && ("VERIFIED".equals(status) || "UPLOADED".equals(status))
                ? "EXPIRED" : status;
    }
}
