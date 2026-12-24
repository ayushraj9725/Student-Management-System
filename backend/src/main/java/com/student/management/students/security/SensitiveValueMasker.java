package com.student.management.students.security;

/**
 * Masks sensitive values for users without the reveal permission.
 * Identifiers (Aadhaar, PEN...) keep their last four characters; free text (allergies, income...) is hidden
 * completely and does not reveal its length.
 */
public final class SensitiveValueMasker {

    public static final String HIDDEN = "********";
    private static final int VISIBLE_TAIL = 4;

    private SensitiveValueMasker() {
    }

    /** Identifier: "123412341234" becomes "********1234". Values of four characters or fewer are fully hidden. */
    public static String maskIdentifier(String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        String trimmed = value.trim();
        if (trimmed.length() <= VISIBLE_TAIL) {
            return HIDDEN;
        }
        return HIDDEN + trimmed.substring(trimmed.length() - VISIBLE_TAIL);
    }

    /** Free text: always fully hidden. */
    public static String maskText(String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        return HIDDEN;
    }
}
