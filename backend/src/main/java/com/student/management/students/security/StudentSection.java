package com.student.management.students.security;

/**
 * Profile sections that have their own read and update permissions
 * (student:{code}:read and student:{code}:update).
 * Health is special: it is never covered by the general student:read and student:update.
 */
public enum StudentSection {
    PERSONAL("personal"),
    ADDRESS("address"),
    PARENTS("parents"),
    PREVIOUS("previous"),
    DOCUMENTS("documents"),
    CUSTOM("custom"),
    HEALTH("health");

    private final String code;

    StudentSection(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public String path() {
        return this == PREVIOUS ? "previous-institution" : code;
    }

    public String fieldSection() {
        return this == PREVIOUS ? "PREVIOUS_INSTITUTION" : name();
    }

    public String readPermission() {
        return "student:" + code + ":read";
    }

    public String updatePermission() {
        return "student:" + code + ":update";
    }

    /** True when the general student:read and student:update permissions cover this section. */
    public boolean coveredByGeneralPermissions() {
        return this != HEALTH;
    }
}
