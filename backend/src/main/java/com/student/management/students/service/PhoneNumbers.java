package com.student.management.students.service;

/** One format for mobile numbers, so saving, searching and the duplicate check compare the same text. */
public final class PhoneNumbers {

    private PhoneNumbers() {
    }

    /** Removes spaces and hyphens. Returns null for null or blank input. */
    public static String normalize(String mobile) {
        if (mobile == null) {
            return null;
        }
        String cleaned = mobile.replaceAll("[\\s\\-]", "");
        return cleaned.isEmpty() ? null : cleaned;
    }
}
