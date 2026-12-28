package com.student.management.iam.catalog;

import com.student.management.applications.registry.ApplicationModule;

import java.util.*;

/**
 * Single source of truth for all system capability permissions, grouped by their owning ApplicationModule.
 * Ensures idempotent seeding, consistent module entitlement mapping, and tenant-scoped role-builder filtering.
 */
public final class PermissionCatalog {

    public record PermissionDefinition(
            String code,
            String description,
            String applicationCode,
            String resource,
            String action
    ) {}

    private static final List<PermissionDefinition> DEFINITIONS = List.of(
            // STUDENT_MANAGEMENT
            def("student:read", "View student directory, profiles, and enrollment rosters", "STUDENT_MANAGEMENT"),
            def("student:create", "Enroll new students and create student profiles", "STUDENT_MANAGEMENT"),
            def("student:update", "Modify student records and guardian details", "STUDENT_MANAGEMENT"),
            def("student:delete", "Archive or remove student records", "STUDENT_MANAGEMENT"),
            def("student:export", "Export student rosters and academic summaries", "STUDENT_MANAGEMENT"),
            def("student:manage", "Bulk import, promote, and configure student lifecycle rules", "STUDENT_MANAGEMENT"),
            def("student:reveal", "See sensitive student values (government IDs, income, health) unmasked", "STUDENT_MANAGEMENT"),
            def("student:personal:read", "View only the personal section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:personal:update", "Edit only the personal section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:address:read", "View only the address section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:address:update", "Edit only the address section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:parents:read", "View only the parents section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:parents:update", "Edit only the parents section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:previous:read", "View only the previous school or college section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:previous:update", "Edit only the previous school or college section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:documents:read", "View only the documents section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:documents:update", "Upload and verify documents in a student profile", "STUDENT_MANAGEMENT"),
            def("student:custom:read", "View only the Custom tab of a student profile", "STUDENT_MANAGEMENT"),
            def("student:custom:update", "Edit only the Custom tab of a student profile", "STUDENT_MANAGEMENT"),
            def("student:health:read", "View the health section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:health:update", "Edit the health section of a student profile", "STUDENT_MANAGEMENT"),
            def("student:health:counselling", "Access counselling notes with the corresponding health permission", "STUDENT_MANAGEMENT"),

            // ADMISSIONS
            def("admission:read", "View admission enquiries and applicant files", "ADMISSIONS"),
            def("admission:create", "Register new admission applications", "ADMISSIONS"),
            def("admission:update", "Edit applicant details and verify documents", "ADMISSIONS"),
            def("admission:approve", "Approve or reject admission applications", "ADMISSIONS"),
            def("admission:delete", "Withdraw or delete draft admission applications", "ADMISSIONS"),
            def("admission:manage", "Configure admission intake cycles and workflow rules", "ADMISSIONS"),

            // ACADEMIC_MANAGEMENT
            def("academic:read", "View classes, sections, subjects, and timetables", "ACADEMIC_MANAGEMENT"),
            def("academic:create", "Create classes, sections, and subject allocations", "ACADEMIC_MANAGEMENT"),
            def("academic:update", "Modify timetables and teacher class assignments", "ACADEMIC_MANAGEMENT"),
            def("academic:delete", "Remove classes or archive academic schedules", "ACADEMIC_MANAGEMENT"),
            def("academic:export", "Export academic schedules and curriculum maps", "ACADEMIC_MANAGEMENT"),
            def("academic:manage", "Configure academic years, terms, and master curriculum", "ACADEMIC_MANAGEMENT"),
            def("course:read", "View academic courses and curriculum tracks", "ACADEMIC_MANAGEMENT"),
            def("course:manage", "Create and modify academic courses", "ACADEMIC_MANAGEMENT"),

            // ATTENDANCE
            def("attendance:read", "View daily student and staff attendance registers", "ATTENDANCE"),
            def("attendance:mark", "Record daily student and staff attendance", "ATTENDANCE"),
            def("attendance:update", "Correct or regularize submitted attendance entries", "ATTENDANCE"),
            def("attendance:delete", "Void erroneous attendance register entries", "ATTENDANCE"),
            def("attendance:export", "Export monthly attendance sheets and summaries", "ATTENDANCE"),
            def("attendance:manage", "Configure attendance cutoff windows and policies", "ATTENDANCE"),

            // FEES_FINANCE
            def("finance:read", "View fee ledgers, student dues, and payment history", "FEES_FINANCE"),
            def("finance:collect", "Record fee payments and issue collection receipts", "FEES_FINANCE"),
            def("finance:update", "Apply fee concessions, waivers, or due adjustments", "FEES_FINANCE"),
            def("finance:void", "Cancel or void erroneous fee receipts", "FEES_FINANCE"),
            def("finance:export", "Export financial ledgers, GST/audit reports, and CSVs", "FEES_FINANCE"),
            def("finance:manage", "Configure fee heads, installment schedules, and fine rules", "FEES_FINANCE"),

            // EXAMINATIONS
            def("exam:read", "View exam schedules, grading scales, and result sheets", "EXAMINATIONS"),
            def("exam:create", "Create exam cycles and assessment schedules", "EXAMINATIONS"),
            def("exam:marks_entry", "Enter and update student assessment marks", "EXAMINATIONS"),
            def("exam:publish", "Approve and publish term report cards", "EXAMINATIONS"),
            def("exam:delete", "Delete draft exam schedules", "EXAMINATIONS"),
            def("exam:manage", "Configure grading rubrics and exam rules", "EXAMINATIONS"),
            def("grade:enter", "Submit academic marks and grades", "EXAMINATIONS"),

            // STAFF_MANAGEMENT
            def("staff:read", "View staff directory, designations, and profiles", "STAFF_MANAGEMENT"),
            def("staff:create", "Onboard and create staff HR profiles", "STAFF_MANAGEMENT"),
            def("staff:update", "Update staff designations and department records", "STAFF_MANAGEMENT"),
            def("staff:delete", "Archive or deactivate staff HR records", "STAFF_MANAGEMENT"),
            def("staff:export", "Export staff directories and HR summaries", "STAFF_MANAGEMENT"),
            def("staff:manage", "Configure HR policies and institutional staff settings", "STAFF_MANAGEMENT"),

            // LIBRARY
            def("library:read", "View book catalog and circulation status", "LIBRARY"),
            def("library:create", "Add books and register library items", "LIBRARY"),
            def("library:update", "Issue, return, and renew library books", "LIBRARY"),
            def("library:delete", "Remove damaged or retired library items", "LIBRARY"),
            def("library:manage", "Configure library lending limits and fine rules", "LIBRARY"),

            // COMMUNICATION
            def("communication:read", "View school circulars and announcement logs", "COMMUNICATION"),
            def("communication:broadcast", "Send circulars and notices to parents and staff", "COMMUNICATION"),
            def("communication:manage", "Configure communication templates and channels", "COMMUNICATION"),

            // REPORTS_ANALYTICS
            def("report:read", "View cross-modular institutional dashboards and reports", "REPORTS_ANALYTICS"),
            def("report:export", "Export student, academic, and institutional reports", "REPORTS_ANALYTICS"),
            def("analytics:view", "View executive KPI trends and analytics", "REPORTS_ANALYTICS"),

            // IAM_GOVERNANCE
            def("iam:read", "View school staff accounts, departments, and roles", "IAM_GOVERNANCE"),
            def("iam:invite", "Invite or provision new staff user accounts", "IAM_GOVERNANCE"),
            def("iam:update", "Update staff group and role assignments", "IAM_GOVERNANCE"),
            def("iam:suspend", "Suspend or reactivate school staff memberships", "IAM_GOVERNANCE"),
            def("rbac:manage", "Manage roles, groups, permissions, and staff memberships", "IAM_GOVERNANCE")
    );

    private static final Map<String, PermissionDefinition> BY_CODE;
    private static final Map<String, String> APP_TITLES;

    static {
        Map<String, PermissionDefinition> codeMap = new LinkedHashMap<>();
        for (PermissionDefinition def : DEFINITIONS) {
            codeMap.put(def.code(), def);
        }
        BY_CODE = Collections.unmodifiableMap(codeMap);

        Map<String, String> titleMap = new LinkedHashMap<>();
        for (ApplicationModule module : ApplicationModule.values()) {
            titleMap.put(module.getCode(), module.getTitle());
        }
        APP_TITLES = Collections.unmodifiableMap(titleMap);
    }

    private PermissionCatalog() {
    }

    private static PermissionDefinition def(String code, String description, String appCode) {
        String[] parts = code.split(":", 2);
        String resource = parts.length > 0 ? parts[0] : code;
        String action = parts.length > 1 ? parts[1] : "access";
        return new PermissionDefinition(code, description, appCode, resource, action);
    }

    public static List<PermissionDefinition> allDefinitions() {
        return DEFINITIONS;
    }

    public static Optional<PermissionDefinition> findByCode(String code) {
        if (code == null) return Optional.empty();
        return Optional.ofNullable(BY_CODE.get(code.trim().toLowerCase()));
    }

    public static String resolveApplicationCode(String code) {
        return findByCode(code)
                .map(PermissionDefinition::applicationCode)
                .orElse("IAM_GOVERNANCE");
    }

    public static String resolveApplicationTitle(String code) {
        String appCode = resolveApplicationCode(code);
        return APP_TITLES.getOrDefault(appCode, appCode);
    }

    public static String resolveResource(String code) {
        return findByCode(code)
                .map(PermissionDefinition::resource)
                .orElseGet(() -> {
                    if (code == null) return "general";
                    int idx = code.indexOf(':');
                    return idx > 0 ? code.substring(0, idx) : code;
                });
    }

    public static String resolveAction(String code) {
        return findByCode(code)
                .map(PermissionDefinition::action)
                .orElseGet(() -> {
                    if (code == null) return "access";
                    int idx = code.indexOf(':');
                    return idx > 0 && idx + 1 < code.length() ? code.substring(idx + 1) : "access";
                });
    }
}
