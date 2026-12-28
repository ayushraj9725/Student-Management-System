package com.student.management.students.security;

/**
 * SpEL expressions for @PreAuthorize (annotation values must be literals).
 * StudentPermissionCatalogTest checks that CAN_VIEW names every student permission.
 */
public final class StudentPermissions {

    public static final String COUNSELLING = "student:health:counselling";

    /** Anyone holding any student permission may open the list and the profile header. */
    public static final String CAN_VIEW = "@perm.hasAny('student:read', 'student:create', 'student:update', "
            + "'student:delete', 'student:export', 'student:manage', 'student:reveal', "
            + "'student:personal:read', 'student:personal:update', 'student:address:read', 'student:address:update', "
            + "'student:parents:read', 'student:parents:update', 'student:previous:read', 'student:previous:update', "
            + "'student:custom:read', 'student:custom:update', "
            + "'student:documents:read', 'student:documents:update', 'student:health:read', 'student:health:update', '" + COUNSELLING + "')";
    public static final String CAN_CREATE = "@perm.has('student:create')";
    public static final String CAN_CHANGE_STATUS = "@perm.hasAny('student:update', 'student:delete')";
    public static final String CAN_MANAGE = "@perm.has('student:manage')";

    private StudentPermissions() {
    }
}