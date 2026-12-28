# Student directory and status

[API index, access rules and errors](README.md) · [Class settings](school_settings.md) · [Profile sections](student_profiles.md)

Base path: `/api/v1/{slug}/students`. Use the numeric `id` from the response in paths. Use `studentCode` for display and search. An `admissionNumber` is a separate, optional school reference.

[StudentController](../../../../backend/src/main/java/com/student/management/students/controller/StudentController.java) → [StudentService](../../../../backend/src/main/java/com/student/management/students/service/StudentService.java) → [StudentServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StudentServiceImpl.java) → [StudentRepository](../../../../backend/src/main/java/com/student/management/students/repository/StudentRepository.java) and [StudentMapper](../../../../backend/src/main/java/com/student/management/students/mapper/StudentMapper.java).

## Search and read a student

`GET /students` and `GET /students/{id}` require directory view access. Neither takes a body. The collection returns a page. The single record returns the profile header, not addresses, contacts or document files.

Example: `GET /api/v1/demo-school/students?q=Rav&status=ACTIVE&standardId=15&page=0&size=20`.

| Optional query | Behavior |
|---|---|
| `q` | Trimmed, case-insensitive prefix on first, last or full name. Exact student code, admission number or normalized parent mobile also match. Blank means no text filter. |
| `status` | Exact student status from the transition table below. Omit for all statuses. |
| `standardId` | Numeric class or course ID. Omit for all classes. |
| `page`, `size` | Shared pagination rules. Order: last name, first name, then student ID. |

The directory excludes pseudonymised students and stays within the current school. Class names and current document progress are resolved in batches for a page. A retired class can still appear on an existing profile. An empty search returns `200` with empty `content`; an unavailable individual student returns `404`.

[StudentResponse](../../../../backend/src/main/java/com/student/management/students/dto/response/StudentResponse.java) is also the result of create and status changes. Example values:

```json
{
  "id": 301, "studentCode": "STU-000301", "admissionNumber": "ADM-301",
  "status": "ACTIVE", "standardId": 15, "standardName": "Class 5",
  "firstName": "Ravi", "middleName": null, "lastName": "Singh", "singleName": false,
  "fullName": "Ravi Singh", "dateOfBirth": "2016-05-12", "gender": "MALE",
  "completionPercent": 43, "readyForRegistration": false, "medicalAlert": false,
  "exitDate": null, "version": 1
}
```

## Completion report

`GET /api/v1/{slug}/students/completion-report` returns `200` with a page of [CompletionRow](../../../../backend/src/main/java/com/student/management/students/dto/response/CompletionRow.java) records. No body is needed. Each row has `id`, `studentCode`, `fullName`, `standardId`, `standardName`, `status`, the overall `completionPercent` and `sections`. Each visible incomplete section contains `percent` and `missingItems`, not student answers. A report does not change stored scores.

Optional filters apply before pagination (`page=0`, `size=20`, maximum 100). Use a positive `standardId`, a `status` from the transition table or a `section`: `personal`, `address`, `parents`, `previous-institution` (also `previous`), `documents`, `custom` or `health`. Omit filters for all classes, statuses and readable registration sections. Health is optional and must be requested explicitly. For example, `?section=documents&status=ACTIVE` checks required documents, including conditional requirements and expired files, and required custom answers in Documents.

[CompletionReportServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/CompletionReportServiceImpl.java) uses the same section read rules as the profile. Invalid filters or pagination return `400`. No matching read permission returns `403`; no matching students returns an empty page. See [report API tests](../../../../backend/src/test/java/com/student/management/students/api/CompletionReportApiTest.java).

## Check possible duplicates

`POST /students/duplicate-check` requires `student:create`. This is a suggestion, not a reservation or a write. [DuplicateCheckRequest](../../../../backend/src/main/java/com/student/management/students/dto/request/DuplicateCheckRequest.java) requires a nonblank first name (up to 100 characters), a past birth date and a nonblank parent mobile (up to 20 characters).

```json
{"firstName":"Ravi","dateOfBirth":"2016-05-12","parentMobile":"9876543210"}
```

`200` returns up to five [DuplicateMatch](../../../../backend/src/main/java/com/student/management/students/dto/response/DuplicateMatch.java) objects, ordered by ID, or `[]`. The match requires the same school, first name ignoring case, date of birth and normalized mobile of a recorded contact. This rule is broader than sibling matching.

```json
[{"id":301,"studentCode":"STU-000301","fullName":"Ravi Singh","dateOfBirth":"2016-05-12","standardId":15,"standardName":"Class 5"}]
```

## Create a student

`POST /students` requires `student:create`. Select an active class from the school's standards. Send [CreateStudentRequest](../../../../backend/src/main/java/com/student/management/students/dto/request/CreateStudentRequest.java), for example:

```json
{
  "firstName":"Ravi", "lastName":"Singh", "dateOfBirth":"2016-05-12",
  "gender":"MALE", "standardId":15, "admissionNumber":"ADM-301",
  "parent":{"relationship":"FATHER","fullName":"Dev Singh","mobile":"9876543210"}
}
```

| Input | Rules |
|---|---|
| `firstName`, `middleName`, `lastName`, `singleName` | First name required. Middle name optional. Last name required unless `singleName=true` (default false). Each name up to 100 characters. Use letters, combining marks, spaces, apostrophes, dots or hyphens. Full name up to 300 characters. |
| `dateOfBirth`, `gender`, `standardId` | Required. Birth date must be in the past. Gender: `MALE`, `FEMALE`, `OTHER`, `PREFER_NOT_TO_SAY`. An inactive or foreign class is invalid (`400`). |
| `parent` | Required primary contact. `fullName` is nonblank, up to 200 characters. `mobile` accepts an optional leading `+`, digits, spaces and hyphens, up to 20 characters. At least seven digits must remain after normalization. |
| `parent.relationship` | One of `FATHER`, `MOTHER`, `BROTHER`, `SISTER`, `GRANDFATHER`, `GRANDMOTHER`, `UNCLE`, `AUNT`, `LEGAL_GUARDIAN`, `OTHER`. The relationship alone does not grant pickup or fee authority. |
| `admissionNumber` | Optional, up to 50 characters. Reuse within the same school is a `409` and cannot be overridden. |
| `duplicateOverrideReason` | Up to 500 characters. If creation detects possible duplicates, it returns `409` unless a nonblank reason is supplied. Review the candidates before resubmitting. |

Creation checks duplicates again even after a clear preflight. It creates the student, generated code, contact, initial profile, completion, initial `ACTIVE` status history and any duplicate override records in a single transaction. Documents are not required at creation. On `201`, retain the returned `id` and `version`.

## Change lifecycle status

`POST /students/{id}/status` accepts [ChangeStatusRequest](../../../../backend/src/main/java/com/student/management/students/dto/request/ChangeStatusRequest.java). Send the target status and current student version. `reason` is limited to 500 characters and required for every exit.

```json
{"status":"INACTIVE","version":1,"reason":"Family requested a temporary withdrawal"}
```

| Current status | Allowed target | Permission |
|---|---|---|
| `APPLICANT` | `ACTIVE`, `WITHDRAWN` | `student:update` |
| `ACTIVE` | `INACTIVE` | `student:delete` |
| `ACTIVE` | `TC_ISSUED`, `PASSED_OUT`, `WITHDRAWN` | `student:update` |
| `INACTIVE` | `ACTIVE` | `student:update` |
| `TC_ISSUED`, `PASSED_OUT`, `WITHDRAWN` | None | No outgoing transition |

`INACTIVE`, `TC_ISSUED`, `PASSED_OUT` and `WITHDRAWN` set `exitDate` to today. Reactivation clears it. This operation writes status history, not a physical deletion. `200` returns the updated header. A stale version returns `409`; a repeated or disallowed transition or missing exit reason returns `400`.

## Test coverage

[Creation and duplicates](../../../../backend/src/test/java/com/student/management/students/api/StudentCreateApiTest.java) · [Search and header](../../../../backend/src/test/java/com/student/management/students/api/StudentSearchApiTest.java) · [Status changes](../../../../backend/src/test/java/com/student/management/students/api/StudentStatusApiTest.java) · [Concurrent changes](../../../../backend/src/test/java/com/student/management/students/api/StudentConcurrencyApiTest.java) · [Query counts](../../../../backend/src/test/java/com/student/management/students/api/StudentQueryBudgetApiTest.java)
