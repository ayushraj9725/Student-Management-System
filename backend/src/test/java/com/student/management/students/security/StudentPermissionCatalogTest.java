package com.student.management.students.security;

import com.student.management.applications.registry.ApplicationModule;
import com.student.management.iam.catalog.PermissionCatalog;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StudentPermissionCatalogTest {

    @Test
    void everyStudentPermissionIsInTheCatalogForTheStudentApplication() {
        Set<String> expected = new HashSet<>(Set.of("student:reveal"));
        for (StudentSection section : StudentSection.values()) {
            expected.add(section.readPermission());
            expected.add(section.updatePermission());
        }
        for (String code : expected) {
            var def = PermissionCatalog.findByCode(code);
            assertTrue(def.isPresent(), "missing in catalog: " + code);
            assertEquals("STUDENT_MANAGEMENT", def.get().applicationCode(), code);
        }
    }

    @Test
    void catalogCodesAreUniqueAndFitTheDatabaseColumns() {
        Set<String> seen = new HashSet<>();
        for (var def : PermissionCatalog.allDefinitions()) {
            assertTrue(seen.add(def.code()), "duplicate permission code: " + def.code());
            assertTrue(def.code().length() <= 100, "code too long: " + def.code());
            assertTrue(def.description().length() <= 255, "description too long: " + def.code());
        }
    }

    @Test
    void holdingOnlyOneSectionPermissionStillOpensTheStudentApplication() {
        Set<String> required = ApplicationModule.STUDENT_MANAGEMENT.getRequiredPermissions();
        PermissionCatalog.allDefinitions().stream()
                .filter(d -> "STUDENT_MANAGEMENT".equals(d.applicationCode()))
                .forEach(d -> assertTrue(required.contains(d.code()),
                        "not in STUDENT_MANAGEMENT required permissions: " + d.code()));
    }

    @Test
    void canViewNamesEveryStudentPermission() {
        PermissionCatalog.allDefinitions().stream()
                .filter(d -> "STUDENT_MANAGEMENT".equals(d.applicationCode()))
                .forEach(d -> assertTrue(StudentPermissions.CAN_VIEW.contains("'" + d.code() + "'"),
                        "CAN_VIEW misses " + d.code()));
    }

    @Test
    void healthPermissionsAreNotPartOfTheGeneralOnes() {
        assertNotEquals("student:read", StudentSection.HEALTH.readPermission());
        assertFalse(StudentSection.HEALTH.coveredByGeneralPermissions());
    }
}
