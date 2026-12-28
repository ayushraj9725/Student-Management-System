# School settings

[API index and errors](README.md) · [Student creation](student_directory.md) · [Student documents](student_documents.md)

Base path: `/api/v1/{slug}/students/settings`. Directory viewers may read standards and active list choices. All other calls here need `student:manage`. Standards and document types return arrays. Custom fields and list choices use [pagination](README.md#shared-response-and-error-rules). A read does not create missing defaults.

## Classes and courses

[StudentSettingsController](../../../../backend/src/main/java/com/student/management/students/controller/StudentSettingsController.java) → [StandardService](../../../../backend/src/main/java/com/student/management/students/service/StandardService.java) → [StandardServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StandardServiceImpl.java) → [StudentStandardRepository](../../../../backend/src/main/java/com/student/management/students/repository/StudentStandardRepository.java) (`sd_standard`).

| Request | Service | Result |
|---|---|---|
| `GET /standards` | `list` | `200` with all classes, including inactive ones, ordered by `sortOrder`, name and ID. Only offer active entries for new students. |
| `POST /standards` | `create` | `201` with the new class. Missing or null `active` defaults to true. Missing or null `sortOrder` defaults to the school’s class count plus one. |
| `PUT /standards/{id}` | `update` | `200` with the updated class. Omitted or null `active` and `sortOrder` keep existing values. Explicit `false` and `0` are saved. |

School onboarding supplies Nursery, LKG, UKG and Class 1 through Class 12. Colleges start with no courses. These settings do not assign sections, academic years or teachers.

[StandardRequest](../../../../backend/src/main/java/com/student/management/students/dto/request/StandardRequest.java) always requires a nonblank `name` of up to 100 characters. Names are trimmed and unique within the school, ignoring case. `sortOrder` is an integer and `active` is a boolean. There is no client version field for standards.

For example, to retire a course without breaking older records, send `PUT /standards/15`:

```json
{"name":"Foundation course","active":false,"sortOrder":0}
```

[StandardResponse](../../../../backend/src/main/java/com/student/management/students/dto/response/StandardResponse.java):

```json
{"id":15,"name":"Foundation course","sortOrder":0,"active":false}
```

An unknown or foreign ID returns `404`. Duplicate names return `409`. Deactivation keeps the class name available to existing students. There is no delete route.

## Document requirements

[DocumentTypeController](../../../../backend/src/main/java/com/student/management/students/controller/DocumentTypeController.java) → [DocumentTypeService](../../../../backend/src/main/java/com/student/management/students/service/DocumentTypeService.java) → [DocumentTypeServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/DocumentTypeServiceImpl.java) → [DocumentMapper](../../../../backend/src/main/java/com/student/management/students/mapper/DocumentMapper.java). The type and policy routes use [DocumentRequest](../../../../backend/src/main/java/com/student/management/students/dto/request/DocumentRequest.java) and [DocumentResponse](../../../../backend/src/main/java/com/student/management/students/dto/response/DocumentResponse.java). Unknown JSON fields are rejected.

| Request | Service | Result |
|---|---|---|
| `GET /document-types` | `list` | `200` with all `Type` records, including inactive ones, ordered by `sortOrder` then ID. |
| `POST /document-types` | `create` | `201` with one `Type`. Omit `version`; a non-null version is invalid. |
| `PUT /document-types/{id}` | `update` | `200` with one `Type`. Send the full configuration and the current **type** version. Use the ID only in the path. |

The [type repository](../../../../backend/src/main/java/com/student/management/students/repository/StudentDocumentTypeRepository.java) stores `sd_document_type`. The default types are Photo and Birth certificate (mandatory), Previous marksheet, Address proof and Parent ID proof (optional), Transfer certificate and Category certificate (conditional). Parent ID proof is sensitive. The built-in photo type updates the student's photo reference; naming a custom type Photo does not set that flag.

Example creation request:

```json
{
  "name":"Benefit approval letter", "requirement":"C",
  "conditionCode":"CATEGORY_BENEFIT", "conditionNote":"Collect when a benefit is claimed",
  "sensitive":true, "active":true, "sortOrder":8
}
```

The response also contains `id`, `version` and the read-only `studentPhoto` flag. Do not send `studentPhoto` on writes. For example, to make type 18 optional, send `PUT /document-types/18` with its latest version and no condition:

```json
{"name":"Benefit approval letter","requirement":"O","sensitive":true,"active":true,"sortOrder":8,"version":0}
```

| Field | Contract |
|---|---|
| `name` | Required, nonblank, up to 100 characters. No control or line/paragraph separator characters. Unique after trimming, ignoring case. |
| `requirement` | Required: `M` mandatory, `O` optional or `C` conditional. |
| `conditionCode` | Required only for `C`. `PREVIOUS_SCHOOL` applies when `firstTimeAdmission=false`. `CATEGORY_BENEFIT` applies when `categoryBenefitClaimed=true`. An unanswered question does not trigger either rule. |
| `conditionNote` | Optional for `C` only, up to 300 characters. It explains the rule; it is not evaluated. |
| `sensitive`, `active` | Both booleans required. An in-use sensitive type cannot become non-sensitive. Create another type instead. |
| `sortOrder`, `version` | Nonnegative integers. Order is required, including on update. Version is required only on update. |

[DocumentRules](../../../../backend/src/main/java/com/student/management/students/validation/DocumentRules.java) applies the settings when reading a student's checklist and calculating document progress. Retiring a type stops new uploads and reviews. Existing documents remain available to authorized readers and no longer count as required.

## Review policy and storage usage

| Request | Service | Result |
|---|---|---|
| `GET /document-policy` | `policy` | `200` with `Policy` for this school. |
| `PUT /document-policy` | `updatePolicy` | `200` with the saved `Policy` and current usage. |

The [policy repository](../../../../backend/src/main/java/com/student/management/students/repository/DocumentPolicyRepository.java) stores `sd_document_policy`. The default `separateReviewer=false` allows the uploader to verify with the right permissions. To require someone else to verify, send both fields, using the nonnegative **policy** version returned by GET:

```json
{"separateReviewer":true,"version":0}
```

Example response:

```json
{"separateReviewer":true,"version":1,"storageBytes":290000}
```

`storageBytes` is read-only. The [file repository](../../../../backend/src/main/java/com/student/management/students/repository/StudentDocumentFileRepository.java) sums the sizes of all stored versions for the school, not just current copies. A new upload can change this number without changing the policy version.

For both types and policy, invalid input returns `400`, missing records return `404`, and stale versions return `409`. A duplicate type name also returns `409`. Reload the affected setting before editing again. Neither setting uses the student profile version.

## Custom fields and lists

[FieldSettingsController](../../../../backend/src/main/java/com/student/management/students/controller/FieldSettingsController.java) returns [FieldResponse](../../../../backend/src/main/java/com/student/management/students/dto/response/FieldResponse.java) records. Use `GET` for a page, `POST` to create without a version and `PUT` with the code appended to the path to replace a setting. Send all required fields and the setting's current `version` on updates. Creation returns `201`; reads and edits return `200`. Invalid settings return `400`, unknown or unowned entries `404`, and duplicates, stale versions or a full field list `409`.

### School-specific questions

`POST /custom-fields` example:

```json
{"code":"bus_stop","label":"Bus stop","section":"CUSTOM","dataType":"DROPDOWN","options":["North","West"],"required":false,"sensitive":false,"retired":false,"sortOrder":0}
```

- [CustomFieldRequest](../../../../backend/src/main/java/com/student/management/students/dto/request/CustomFieldRequest.java) requires a lowercase code (start with a letter, then letters, digits or underscores; maximum 50), label (100), section, data type, all three flags and nonnegative sort order. `helpText` (300) and `defaultValue` (200) are optional. A default must match the type. Sensitive fields cannot have defaults. Health fields are always sensitive.
- Choose `PERSONAL`, `ADDRESS`, `PARENTS`, `PREVIOUS_INSTITUTION`, `DOCUMENTS`, `HEALTH` or `CUSTOM`. Types are `TEXT`, `NUMBER`, `DATE` and `DROPDOWN`. Only dropdowns take choices: 1–100 distinct, trimmed strings of up to 200 characters. The response adds `version`. See [section answers](student_profiles.md#custom-answers).
- [CustomFieldServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/CustomFieldServiceImpl.java) allows 20 active `sd_custom_field` rows per school. `GET /custom-fields` includes retired definitions last. Code and type never change. Once used, a field cannot move, change sensitivity or lose options. To retire it, send `PUT /custom-fields/bus_stop` with `retired:true` and the current version. This frees a slot but keeps the code, answers and history. Retirement is permanent.

### Shared lists and school additions

`POST /lookups/MOTHER_TONGUE` example:

```json
{"code":"BHO","label":"Bhojpuri","active":true,"sortOrder":0}
```

[LookupRequest](../../../../backend/src/main/java/com/student/management/students/dto/request/LookupRequest.java) requires an uppercase code (same character rules as above, maximum 40), label (150), active flag and nonnegative sort order. The response adds `listCode`, `global` and `version`. `GET /lookups/{listCode}` returns active shared and school choices by default. Managers can add `?includeInactive=true`.

[LookupServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/LookupServiceImpl.java) checks `sd_lookup_value` for `NATIONALITY`, `MOTHER_TONGUE`, `BOARD`, `MEDIUM` and `QUALIFICATION`. A school cannot edit or duplicate a global code. To stop offering a school choice, send `PUT /lookups/MOTHER_TONGUE/BHO` with `active:false` and its version. Existing answers remain readable.

## Test coverage

- [FieldSettingsApiTest](../../../../backend/src/test/java/com/student/management/students/api/FieldSettingsApiTest.java): permissions, school isolation, list choices, version checks and concurrent requests for the last slot.
- [StandardApiTest](../../../../backend/src/test/java/com/student/management/students/api/StandardApiTest.java): school and college defaults, create, rename, deactivate, null, zero, permissions and isolation.
- [DocumentSettingsApiTest](../../../../backend/src/test/java/com/student/management/students/api/DocumentSettingsApiTest.java): defaults, versioned types, tenant boundaries and conditional requirements.
- [StudentDocumentApiTest](../../../../backend/src/test/java/com/student/management/students/api/StudentDocumentApiTest.java): storage usage, replacement history and separate verification.
