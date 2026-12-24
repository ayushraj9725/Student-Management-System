package com.student.management.students.enums;

/** Lifecycle status of a student. The exit statuses start the 3-year retention clock. */
public enum StudentStatus {
    APPLICANT,
    ACTIVE,
    INACTIVE,
    TC_ISSUED,
    PASSED_OUT,
    WITHDRAWN;

    public boolean isExit() {
        return this == INACTIVE || this == TC_ISSUED || this == PASSED_OUT || this == WITHDRAWN;
    }
}
