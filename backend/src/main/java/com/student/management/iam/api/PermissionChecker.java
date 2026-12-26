package com.student.management.iam.api;

/** Checks the current caller's permission in the active tenant. */
public interface PermissionChecker {
    boolean has(String permissionCode);
}
