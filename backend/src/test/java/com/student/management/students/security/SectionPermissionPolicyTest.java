package com.student.management.students.security;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.student.management.students.security.StudentSection.*;
import static org.junit.jupiter.api.Assertions.*;

class SectionPermissionPolicyTest {

    private static final Set<StudentSection> NON_HEALTH = Set.of(PERSONAL, ADDRESS, PARENTS, PREVIOUS, DOCUMENTS, CUSTOM);

    @Test
    void generalReadCoversEverySectionExceptHealth() {
        List<String> perms = List.of("student:read");
        assertEquals(NON_HEALTH, SectionPermissionPolicy.readableSections(perms));
        assertFalse(SectionPermissionPolicy.canRead(HEALTH, perms));
        assertTrue(SectionPermissionPolicy.updatableSections(perms).isEmpty());
    }

    @Test
    void generalUpdateCoversEverySectionExceptHealthAndImpliesRead() {
        List<String> perms = List.of("student:update");
        assertEquals(NON_HEALTH, SectionPermissionPolicy.updatableSections(perms));
        assertEquals(NON_HEALTH, SectionPermissionPolicy.readableSections(perms));
        assertFalse(SectionPermissionPolicy.canRead(HEALTH, perms));
        assertFalse(SectionPermissionPolicy.canUpdate(HEALTH, perms));
    }

    @Test
    void healthNeedsItsOwnPermission() {
        assertTrue(SectionPermissionPolicy.canRead(HEALTH, List.of("student:health:read")));
        assertFalse(SectionPermissionPolicy.canUpdate(HEALTH, List.of("student:health:read")));
        assertTrue(SectionPermissionPolicy.canUpdate(HEALTH, List.of("student:health:update")));
        assertTrue(SectionPermissionPolicy.canRead(HEALTH, List.of("student:health:update")));
        assertFalse(SectionPermissionPolicy.canRead(HEALTH, List.of("student:read", "student:update", "student:manage")));
    }

    @Test
    void sectionPermissionGivesOnlyThatSection() {
        List<String> perms = List.of("student:parents:read");
        assertEquals(Set.of(PARENTS), SectionPermissionPolicy.readableSections(perms));
        assertTrue(SectionPermissionPolicy.updatableSections(perms).isEmpty());
        assertTrue(SectionPermissionPolicy.canViewDirectory(perms));
    }

    @Test
    void sectionUpdateGivesReadAndUpdateOfThatSectionOnly() {
        List<String> perms = List.of("student:address:update");
        assertEquals(Set.of(ADDRESS), SectionPermissionPolicy.readableSections(perms));
        assertEquals(Set.of(ADDRESS), SectionPermissionPolicy.updatableSections(perms));
    }

    @Test
    void everySectionPermissionWorksForEverySection() {
        for (StudentSection section : StudentSection.values()) {
            assertEquals(Set.of(section), SectionPermissionPolicy.readableSections(List.of(section.readPermission())));
            assertEquals(Set.of(section), SectionPermissionPolicy.updatableSections(List.of(section.updatePermission())));
        }
    }

    @Test
    void permissionOfAnotherSectionDoesNotLeak() {
        assertFalse(SectionPermissionPolicy.canRead(PERSONAL, List.of("student:parents:update")));
        assertFalse(SectionPermissionPolicy.canRead(DOCUMENTS, List.of("student:health:update")));
    }

    @Test
    void noPermissionsMeansNoAccessAndNoDirectory() {
        for (List<String> none : List.of(List.<String>of(), List.of("attendance:mark", "finance:read", "iam:read"))) {
            assertTrue(SectionPermissionPolicy.readableSections(none).isEmpty());
            assertTrue(SectionPermissionPolicy.updatableSections(none).isEmpty());
            assertFalse(SectionPermissionPolicy.canViewDirectory(none));
        }
        assertFalse(SectionPermissionPolicy.canViewDirectory(null));
        assertFalse(SectionPermissionPolicy.canRead(PERSONAL, null));
        assertFalse(SectionPermissionPolicy.canRead(null, List.of("student:read")));
        assertFalse(SectionPermissionPolicy.canUpdate(null, List.of("student:update")));
    }

    @Test
    void createExportDeleteManageRevealGiveNoSectionAccess() {
        List<String> perms = List.of("student:create", "student:export", "student:delete", "student:manage", "student:reveal");
        assertTrue(SectionPermissionPolicy.readableSections(perms).isEmpty());
        assertTrue(SectionPermissionPolicy.updatableSections(perms).isEmpty());
        assertTrue(SectionPermissionPolicy.canViewDirectory(perms));
    }

    @Test
    void permissionCodesHaveTheDocumentedShape() {
        assertEquals("student:personal:read", PERSONAL.readPermission());
        assertEquals("student:previous:update", PREVIOUS.updatePermission());
        assertEquals("student:health:read", HEALTH.readPermission());
    }
}
