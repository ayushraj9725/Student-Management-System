# Student Management API design

This is the reference for **implemented** Student Management APIs. Find a route below, then open its feature page for request examples, response fields, validation, storage and tests. The [directory design](../01_student_directory_design.md) also describes future work; it is not a list of live endpoints.

## Start with a workflow

| Goal | Where to start |
|---|---|
| Add a student | [Choose an active class from the list](school_settings.md), then [check duplicates and create the student](student_directory.md). Keep the returned `id` and `version`. |
| Complete a profile | [Read and edit sections](student_profiles.md). Use the latest returned version for each edit. Check completion and the missing items the caller may see. |
| Print a record | [Preview, download a profile or print an emergency card](student_profiles.md#preview-and-pdf-downloads). |
| Add a school-specific question | [Define the field or extend a list](school_settings.md#custom-fields-and-lists), then [save the student's answer](student_profiles.md#custom-answers). |
| Record medical information | [Student health and measurements](student_health.md) covers consent, alerts, restricted notes and growth history. |
| Collect evidence | [Configure requirements](school_settings.md), then [upload, review and download documents](student_documents.md). |
| Understand storage | [Current implementation](../../technical_discussions/document_management/README.md) and [production plan](../../technical_discussions/document_management/production_storage.md). |
| Read data from another module | [Internal Java contracts](module_interfaces.md). These methods are not HTTP endpoints. |

## Request lifecycle

Use the configured API prefix, normally `/api/v1`. **Prepend `/api/v1/{slug}` to each route below.** For example, `GET /students/301` becomes `GET /api/v1/demo-school/students/301`. Do not send a trailing slash for the collection. IDs are numeric internal references, not the displayed student code.

```http
GET /api/v1/demo-school/students/301 HTTP/1.1
Authorization: Bearer <access-token>
Accept: application/json
```

- Send the school user's access token. The [tenant filter](../../../../backend/src/main/java/com/student/management/shared/filter/TenantContextFilter.java) resolves the school context. [CallerContext](../../../../backend/src/main/java/com/student/management/shared/context/CallerContext.java) checks the slug and write access. Never take `organizationId` from a request body.
- The school must have `STUDENT_MANAGEMENT`. The controller checks [student permissions](../../../../backend/src/main/java/com/student/management/students/security/StudentPermissions.java). The service checks section, student and document access. Suspended schools can read but cannot edit business records.
- Send `Content-Type: application/json` for request bodies except file uploads. Use `YYYY-MM-DD` for dates and ISO timestamps with an offset for instants. Send real JSON booleans and numbers.
- Controllers pass validated request objects to services. A service owns the transaction and scopes lookups to the verified school. [Repositories](../../../../backend/src/main/java/com/student/management/students/repository) use JPA. [Mappers](../../../../backend/src/main/java/com/student/management/students/mapper) build response objects instead of returning database entities. Successful writes are reported after commit.

## Permission key

- **View**: any permission listed in `StudentPermissions.CAN_VIEW`. This opens the directory and header, not every section.
- **Read X**: `student:X:read`, `student:X:update`, `student:read` or `student:update` for the sections in this index. **Edit X**: `student:X:update` or `student:update`. General permissions do not cover health. See [SectionPermissionPolicy](../../../../backend/src/main/java/com/student/management/students/security/SectionPermissionPolicy.java).
- **Create**, **Manage**, **Delete** and **Update** mean `student:create`, `student:manage`, `student:delete` and `student:update` respectively. Delete here authorizes making a student inactive, not deleting a row.
- Sensitive files also require `student:reveal`. Custody notes require `rbac:manage` in addition to section access. These permissions do not grant access to another school.
- **Read health** requires `student:health:read` or `student:health:update`. **Edit health** requires `student:health:update`. Counselling notes also require `student:health:counselling`.

## Route index

The handler column names the controller method. The feature pages link each controller to the service, data types and test cases. A list is a JSON array; a page is a JSON object with pagination fields.

**Which version should I send?** Status, profile sections (including custom answers), uploads and reviews share one student `version`. Each custom field, list choice, document type and review policy has its own `version`. Standards do not take a version. Always use the revision from the record you are editing.

### [Student directory and status](student_directory.md) · `StudentController`

| Method and route | Handler | Permission | Success |
|---|---|---|---|
| `GET /students` | `search` | View | 200 · page of `StudentResponse` |
| `GET /students/completion-report` | `completionReport` | Read a matching section | 200 · page of `CompletionRow` |
| `GET /students/{id}` | `get` | View | 200 · `StudentResponse` |
| `POST /students/duplicate-check` | `duplicateCheck` | Create | 200 · list of `DuplicateMatch` |
| `POST /students` | `create` | Create | 201 · `StudentResponse` |
| `POST /students/{id}/status` | `changeStatus` | Delete for `INACTIVE`, otherwise Update | 200 · `StudentResponse` |

### [Student profiles](student_profiles.md) · `StudentProfileController`

| Method and route | Handler | Permission | Result |
|---|---|---|---|
| `GET /students/{id}/sections/{section}` | `section` | Read requested section | 200 · `Section` |
| `POST /students/{id}/reveal` | `reveal` | `student:reveal` and section access | 200 · `RevealedField` |
| `PUT /students/{id}/sections/personal` | `personal` | Edit personal | 200 · `Section` |
| `PUT /students/{id}/sections/address` | `address` | Edit address | 200 · `Section` |
| `PUT /students/{id}/sections/parents` | `parents` | Edit parents | 200 · `Section` |
| `PUT /students/{id}/sections/previous-institution` | `previous` | Edit previous | 200 · `Section` |
| `PUT /students/{id}/sections/documents` | `documents` | Edit documents | 200 · `Section` (custom answers only) |
| `PUT /students/{id}/sections/custom` | `custom` | Edit custom | 200 · `Section` |
| `PUT /students/{id}/sections/health` | `health` | Edit health | 200 · [Health section](student_health.md) |
| `GET /students/{id}/sections/health/measurements` | `measurements` | Read health | 200 · page of [Measurement](student_health.md) |
| `PUT /students/{id}/sections/{section}` | `unknownSection` | View | 404 · fallback only, not a generic save |
| `GET /students/{id}/completion` | `completion` | View | 200 · `Completion` with visible sections |
| `GET /students/{id}/history` | `history` | Any readable section | 200 · page of profile `Change` |
| `GET /students/{id}/siblings` | `siblings` | Read parents | 200 · page of `Sibling` |

### [Preview and PDF downloads](student_profiles.md#preview-and-pdf-downloads) · `StudentReportController`

| Method and route | Handler | Permission | Success |
|---|---|---|---|
| `GET /students/{id}/preview` | `preview` | `student:export` and section access | 200 · HTML |
| `GET /students/{id}/download` | `download` | `student:export` and section access | 200 · profile PDF |
| `GET /students/{id}/emergency-card` | `emergencyCard` | `student:export` and card section access | 200 · emergency PDF |

### [School settings](school_settings.md) · `StudentSettingsController`, `DocumentTypeController` and `FieldSettingsController`

| Method and route | Handler | Permission | Success |
|---|---|---|---|
| `GET /students/settings/standards` | `standards` | View | 200 · list of `StandardResponse` |
| `POST /students/settings/standards` | `createStandard` | Manage | 201 · `StandardResponse` |
| `PUT /students/settings/standards/{id}` | `updateStandard` | Manage | 200 · `StandardResponse` |
| `GET /students/settings/document-types` | `list` | Manage | 200 · list of `Type` |
| `POST /students/settings/document-types` | `create` | Manage | 201 · `Type` |
| `PUT /students/settings/document-types/{id}` | `update` | Manage | 200 · `Type` |
| `GET /students/settings/document-policy` | `policy` | Manage | 200 · `Policy` |
| `PUT /students/settings/document-policy` | `updatePolicy` | Manage | 200 · `Policy` |
| `GET /students/settings/custom-fields` | `definitions` | Manage | 200 · page of `Definition` |
| `POST /students/settings/custom-fields` | `createField` | Manage | 201 · `Definition` |
| `PUT /students/settings/custom-fields/{code}` | `updateField` | Manage | 200 · `Definition` |
| `GET /students/settings/lookups/{listCode}` | `choices` | View; Manage for inactive choices | 200 · page of `Choice` |
| `POST /students/settings/lookups/{listCode}` | `createChoice` | Manage | 201 · `Choice` |
| `PUT /students/settings/lookups/{listCode}/{code}` | `updateChoice` | Manage | 200 · `Choice` |

### [Student documents](student_documents.md) · `StudentDocumentController`

| Method and route | Handler | Permission | Success |
|---|---|---|---|
| `GET /students/{id}/documents` | `checklist` | Read documents | 200 · `Checklist` |
| `POST /students/{id}/documents/{typeId}/files` | `upload` | Edit documents | 201 · document `Change` |
| `PUT /students/{id}/documents/{docId}/status` | `review` | Edit documents | 200 · document `Change` |
| `GET /students/{id}/documents/{docId}/files` | `versions` | Read documents | 200 · page of `FileVersion` |
| `GET /students/{id}/documents/{docId}/files/{fileId}` | `link` | Read documents | 200 · `Link` |
| `GET /students/{id}/documents/{docId}/files/{fileId}/content` | `download` | Read documents and valid ticket | 200 · binary attachment |

## Shared response and error rules

Paged requests default to `page=0&size=20`. Page must be nonnegative, size must be 1–100 and `page × size` must fit a signed 32-bit integer. [PageResponse](../../../../backend/src/main/java/com/student/management/shared/dto/PageResponse.java) example:

```json
{"content": [], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0}
```

The [exception handler](../../../../backend/src/main/java/com/student/management/exception/GlobalExceptionHandler.java) returns JSON errors. A typical validation response is shown below. Field errors are optional; do not parse the message to determine the HTTP status.

```json
{
  "timestamp": "2026-12-10T10:00:00+05:30",
  "status": 400,
  "error": "Validation Failed",
  "message": "Please correct the errors in the form fields.",
  "errors": {"firstName": "must not be blank"}
}
```

| Status | Client action |
|---|---|
| `400` | Correct invalid fields, dates, page limits, transitions or file content. |
| `401` | Sign in again if authentication has expired. |
| `403` | Check application access, permissions, reviewer rules and school suspension. |
| `404` | Check slug, resource ownership, section name or download expiry. Do not assume the record exists in another school. |
| `409` | Reload a stale record and compare changes, or resolve a duplicate. Do not blindly repeat a write. |
| `413` | Reduce the upload to at most 2 MB. |
| `500` | Report the request reference. Do not log tokens, file bytes, download tickets or personal data. Check the latest state before retrying. |

## Maintain this reference

When a controller changes, update its row and feature page together. Include the exact method, path, inputs, defaults, response, permissions, side effects, failures and links to public API tests. Add a feature page for a new business area, not for a release number.
