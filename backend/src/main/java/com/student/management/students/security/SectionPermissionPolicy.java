package com.student.management.students.security;

import com.student.management.iam.api.PermissionChecker;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * Answers "can this user read or update this profile section?" from the user's effective permission codes.
 * One place for the rule, so controllers and services never repeat it.
 * <ul>
 *   <li>Read: student:{section}:read or :update, or (every section except Health) student:read or student:update.</li>
 *   <li>Update: student:{section}:update, or (every section except Health) student:update.</li>
 *   <li>Health is never covered by the general permissions.</li>
 *   <li>The student list and profile header need any student permission.</li>
 * </ul>
 */
public final class SectionPermissionPolicy {

    public static final String READ = "student:read";
    public static final String UPDATE = "student:update";
    private static final String PREFIX = "student:";

    private SectionPermissionPolicy() {
    }

    public static Set<String> heldBy(PermissionChecker perm) {
        Set<String> held = new HashSet<>();
        if (perm.has(READ)) held.add(READ);
        if (perm.has(UPDATE)) held.add(UPDATE);
        for (StudentSection section : StudentSection.values()) {
            if (perm.has(section.readPermission())) held.add(section.readPermission());
            if (perm.has(section.updatePermission())) held.add(section.updatePermission());
        }
        return held;
    }

    public static boolean canViewDirectory(Collection<String> permissions) {
        if (permissions == null) {
            return false;
        }
        return permissions.stream().anyMatch(p -> p != null && p.startsWith(PREFIX));
    }

    public static boolean canRead(StudentSection section, Collection<String> permissions) {
        if (section == null || permissions == null) {
            return false;
        }
        if (permissions.contains(section.readPermission()) || permissions.contains(section.updatePermission())) {
            return true;
        }
        return section.coveredByGeneralPermissions()
                && (permissions.contains(READ) || permissions.contains(UPDATE));
    }

    public static boolean canUpdate(StudentSection section, Collection<String> permissions) {
        if (section == null || permissions == null) {
            return false;
        }
        if (permissions.contains(section.updatePermission())) {
            return true;
        }
        return section.coveredByGeneralPermissions() && permissions.contains(UPDATE);
    }

    public static Set<StudentSection> readableSections(Collection<String> permissions) {
        Set<StudentSection> result = EnumSet.noneOf(StudentSection.class);
        for (StudentSection section : StudentSection.values()) {
            if (canRead(section, permissions)) {
                result.add(section);
            }
        }
        return result;
    }

    public static Set<StudentSection> updatableSections(Collection<String> permissions) {
        Set<StudentSection> result = EnumSet.noneOf(StudentSection.class);
        for (StudentSection section : StudentSection.values()) {
            if (canUpdate(section, permissions)) {
                result.add(section);
            }
        }
        return result;
    }
}
