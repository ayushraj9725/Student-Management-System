# Student data for other Java modules

[HTTP API index](README.md) · [Profile completion](student_profiles.md) · [School settings](school_settings.md)

These are **read-only Java calls inside the backend**, not HTTP requests. Inject the interfaces from `com.student.management.students.api`. Do not import the Student module's repositories, entities or internal services. The contracts do not expose a write operation.

## Caller responsibilities

The HTTP controllers use an authenticated school context. These Java methods instead accept a school ID explicitly. They scope lookups to that ID, but do not authenticate the caller or apply the HTTP controller's permission checks. The calling module must authorize the operation and obtain `organizationId` from a trusted source. Never pass through a school ID supplied by the browser.

For example, a service that has already checked access can use the school from its verified caller:

```java
Optional<StudentSummary> summary = directory.findSummary(caller.organizationId(), studentId);
```

Treat an empty result as unavailable. Do not retry with another school. A student ID identifies the row; `studentCode` is the permanent display reference.

## StudentDirectoryApi

[StudentDirectoryApi](../../../../backend/src/main/java/com/student/management/students/api/StudentDirectoryApi.java) → [StudentDirectoryServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StudentDirectoryServiceImpl.java) → [StudentRepository](../../../../backend/src/main/java/com/student/management/students/repository/StudentRepository.java) and [StudentMapper](../../../../backend/src/main/java/com/student/management/students/mapper/StudentMapper.java).

| Method | Return type | Meaning |
|---|---|---|
| `findSummary(Long organizationId, Long studentId)` | `Optional<StudentSummary>` | A small student record, or empty if missing, outside the school or pseudonymised. Check `status` separately if the workflow needs an active student. |
| `findRegistrationState(Long organizationId, Long studentId)` | `Optional<RegistrationState>` | Overall completion and missing items with the same student visibility rules. It does not register the student. |
| `findSiblings(Long organizationId, Long studentId, int page, int size)` | `List<StudentSummary>` | Possible siblings, sorted by full name then ID. Empty for an unavailable student or no matches. The result has no page totals. |

[StudentSummary](../../../../backend/src/main/java/com/student/management/students/api/StudentSummary.java) contains `id`, `studentCode`, `fullName`, `status`, `standardId` and the boolean `medicalAlert`. It does not include contact details, diagnoses or document files.

`StudentDirectoryApi.RegistrationState` contains `completionPercent`, `readyForRegistration` and `missingItems`. It uses [ProfileCompletionServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/ProfileCompletionServiceImpl.java), including current document requirements and expiry. All three fields exclude optional Health. The HTTP completion response additionally filters section details by the viewer's permissions.

Sibling suggestions use a shared father or mother mobile in the same school. A shared guardian alone is not enough. Pass a zero-based page and a size of 1–100. The [page validator](../../../../backend/src/main/java/com/student/management/shared/context/CallerContext.java) rejects a negative page, invalid size or offset above the signed integer limit for a visible student. These matches are not confirmed family links.

## ClassCatalog

[ClassCatalog](../../../../backend/src/main/java/com/student/management/students/api/ClassCatalog.java) → [StandardServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StandardServiceImpl.java) → [StudentStandardRepository](../../../../backend/src/main/java/com/student/management/students/repository/StudentStandardRepository.java).

| Method | Return type | Meaning |
|---|---|---|
| `activeName(Long organizationId, Long standardId)` | `Optional<String>` | Name for a new assignment. Empty for an inactive, missing or foreign class. |
| `names(Long organizationId, Collection<Long> ids)` | `Map<Long, String>` | One batch of class names, including inactive classes for older records. Duplicate IDs collapse. Missing and foreign IDs have no entry. Empty input gives an empty map. |
| `afterFirstLevel(Long organizationId, Long standardId)` | `boolean` | True if the school has an active class and the supplied ID differs from its first active class, ordered by sort order, name and ID. False if none are active. |

`afterFirstLevel` compares IDs; it does **not** validate that the supplied ID exists or belongs to the school. Use a known student class for this rule and `activeName` to validate a new assignment. [StudentServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StudentServiceImpl.java) uses `activeName` on creation and `names` for directory results. Completion uses `afterFirstLevel` for transfer certificate details. These references do not describe yearly section or teacher assignments.

## Verification paths

| Contract | Tests |
|---|---|
| Student summary | [StudentDirectoryApiTest](../../../../backend/src/test/java/com/student/management/students/api/StudentDirectoryApiTest.java) calls `findSummary` directly, including foreign and pseudonymised records. |
| Medical alert | [StudentHealthApiTest](../../../../backend/src/test/java/com/student/management/students/api/StudentHealthApiTest.java) checks that saving or clearing [Health](student_health.md) updates the flag without exposing its cause. |
| Registration state | [StudentCompletionApiTest](../../../../backend/src/test/java/com/student/management/students/api/StudentCompletionApiTest.java) and [StudentDocumentApiTest](../../../../backend/src/test/java/com/student/management/students/api/StudentDocumentApiTest.java) check readiness, missing items and document changes. |
| Siblings | [StudentProfileApiTest](../../../../backend/src/test/java/com/student/management/students/api/StudentProfileApiTest.java) compares API suggestions with Java results. |
| Class lookup | Covered indirectly by [student creation](../../../../backend/src/test/java/com/student/management/students/api/StudentCreateApiTest.java), [directory search](../../../../backend/src/test/java/com/student/management/students/api/StudentSearchApiTest.java), [query counts](../../../../backend/src/test/java/com/student/management/students/api/StudentQueryBudgetApiTest.java) and the previous-institution cases in `StudentCompletionApiTest`. |
