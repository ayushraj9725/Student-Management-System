package com.student.management.communication.api;

/**
 * Extensible audience target types.
 * Phase 1 resolves IAM-backed targets; future modules register resolvers for student/parent targets.
 */
public enum AudienceTargetType {
    ALL_TENANT_USERS,
    SCHOOL_GROUPS,
    ROLES,
    INDIVIDUAL_USERS,
    ALL_TEACHERS,
    ALL_STUDENTS,
    ALL_PARENTS,
    STUDENTS_BY_CLASS_SECTION,
    PARENTS_BY_CLASS_SECTION
}
