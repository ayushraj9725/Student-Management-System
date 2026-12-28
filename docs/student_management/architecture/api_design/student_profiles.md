# Student profiles, history and completion

[API index, permissions and errors](README.md) · [Student directory](student_directory.md) · [Documents](student_documents.md)

Base path: `/api/v1/{slug}/students/{id}`. Start with the student's numeric ID. Read only the section being edited. The **version belongs to the whole student**, not to a tab. An edit in another tab, a status change or a document review can make a form stale.

[StudentProfileController](../../../../backend/src/main/java/com/student/management/students/controller/StudentProfileController.java) → [StudentProfileService](../../../../backend/src/main/java/com/student/management/students/service/StudentProfileService.java) → [StudentProfileServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StudentProfileServiceImpl.java). The service checks access, locks the student for a save and compares versions. [ProfileSectionServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/ProfileSectionServiceImpl.java) merges edits. The data, history and completion changes commit or roll back together.

## Read or save a section

`GET /sections/{section}` calls `read` and requires read access to that section. Each supported `PUT` calls `save` with a different [ProfileRequest.Edit](../../../../backend/src/main/java/com/student/management/students/dto/request/ProfileRequest.java) type. Both return `200` and a [StudentProfile.Section](../../../../backend/src/main/java/com/student/management/students/dto/response/StudentProfile.java). Unknown GET and PUT section names return `404`; the generic PUT mapping is only a fallback.

| GET section name | Write route | Edit permission key | Data type and storage |
|---|---|---|---|
| `personal` | `PUT /sections/personal` | `student:personal:update` | `Personal` → `sd_student`, `sd_personal` |
| `address` | `PUT /sections/address` | `student:address:update` | `Address` → `sd_address` |
| `parents` | `PUT /sections/parents` | `student:parents:update` | `Family` → `sd_parent`, `sd_emergency_contact`, `sd_pickup_person` |
| `previous-institution` | `PUT /sections/previous-institution` | `student:previous:update` | `Previous` → `sd_previous_institution` |
| `documents` | `PUT /sections/documents` | `student:documents:update` | Custom answers only; [file operations](student_documents.md) are separate. |
| `custom` | `PUT /sections/custom` | `student:custom:update` | Custom answers only. |
| [health](student_health.md) | `PUT /sections/health` | `student:health:update` | `Health` → `sd_health`, `sd_health_measurement`, `sd_student.medical_alert` |

For each row, the corresponding `:read` or `:update` permission allows reading. General `student:read` and `student:update` cover every section except Health. `canUpdate` also reflects suspension. The previous institution label is `Previous school` or `Previous college` according to the tenant.

Example: `PUT /api/v1/demo-school/students/301/sections/personal`:

```json
{"version":1,"reason":"Corrected spelling from birth certificate","data":{"firstName":"Ravee","nickname":null}}
```

Shortened response:

```json
{
  "version":2,"section":"personal","label":"Personal","canUpdate":true,
  "data":{"firstName":"Ravee","lastName":"Singh","fullName":"Ravee Singh","nickname":null}
}
```

### Partial save rules

- Send `version` and a `data` object. `reason` is optional unless an identity field actually changes. Use at most 500 characters. Unknown or read-only fields and invalid types return `400`. Do not send the response envelope back as a request.
- [Patch](../../../../backend/src/main/java/com/student/management/students/dto/request/Patch.java) distinguishes omission (keep) from explicit `null` (clear if allowed). Send plain JSON values, not a `value` wrapper. `false` and `0` are real changes. Text is trimmed; blank text becomes null. Lists have replacement rules below.
- A stale `version` returns `409`. Fetch the section again and compare changes before submitting. Keep the returned version even when an edit made no change. No permission returns `403`; an unavailable student returns `404`.
- [ProfileFields](../../../../backend/src/main/java/com/student/management/students/validation/ProfileFields.java) accepts phone text up to 20 characters, normalized to an optional `+` and 7–19 digits. Emails allow up to 150 characters. Dates use `YYYY-MM-DD`, year 1 or later, not in the future. Text limits below are in characters.

## Custom answers

Section responses include `customFields`, an ordered array of `{field, value, suggested}` entries for active [definitions](school_settings.md#custom-fields-and-lists). Render them after the fixed fields, never on the short Add Student form. Show `field.required` without blocking partial saves. When `suggested` is true, `value` is a suggestion, not a saved answer. Let staff accept or clear it explicitly.

Send only changed answers in `customValues`, alongside the normal `data` object. Use `{}` for `data` when editing only custom answers. Example for `PUT /sections/custom`:

```json
{"version":2,"data":{},"customValues":{"bus_stop":"West"}}
```

[CustomAnswerServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/CustomAnswerServiceImpl.java) saves `sd_custom_field_value` in the same transaction as the section. Omit a key to keep it. A null or blank answer clears it and suppresses any suggested default. A null map, retired field or key from another section returns `400`. A default does not count until saved.

Send text (up to 2,000 characters), a decimal number or decimal string, a valid `YYYY-MM-DD` date or an exact dropdown choice. Stored answers are returned as strings or null. Sensitive answers are masked in responses and history. Health answers need consent to record new information and never affect registration. [API tests](../../../../backend/src/test/java/com/student/management/students/api/CustomAnswerApiTest.java) cover access, masking, validation, rollback, retirement and query counts.

Use active [list codes](school_settings.md#shared-lists-and-school-additions) for `nationalityCode` (NATIONALITY), `motherTongueCode` (MOTHER_TONGUE), `boardOrUniversity` (BOARD), `mediumOfInstruction` (MEDIUM) and parent `qualification` (QUALIFICATION). New selections are stored in uppercase, up to 40 characters. Unchanged legacy or inactive values do not block other edits.

## Personal details

[ProfileSections](../../../../backend/src/main/java/com/student/management/students/validation/ProfileSections.java) validates the merged record. A missing nationality lowers completion but does not prevent a partial save.

| Fields in `data` | Rules |
|---|---|
| `firstName`, `middleName`, `lastName`, `singleName`, `dateOfBirth`, `gender` | Changing any of these requires a nonblank reason. Use the [directory name and gender rules](student_directory.md). Keep first name, birth date and gender. Last name is required unless `singleName` is true. `singleName` cannot be null. |
| `nameAsPerGovtId`, `nameLocalScript`, `nickname`, `placeOfBirth` | First two up to 300 each, nickname 100, birthplace 200. |
| `nationalityCode`, `motherTongueCode`, `religion`, `bloodGroup`, `identificationMarks` | Limits: 40, 40, 500, 20 and 500 respectively. |
| `socialCategory`, `categoryBenefitClaimed`, `minorityStatus` | Category: `GENERAL`, `SC`, `ST`, `OBC` or `EWS`. The nullable benefit boolean controls the category document rule independently. Minority status: `Y` or `N`. |
| `specialNeeds`, `specialNeedsType` | `Y` or `N`, and text up to 500. With consent, `Y` changes the Health checklist only. |
| `birthCertificateNumber`, `governmentId`, `governmentIdConsent`, `pen`, `apaar` | Certificate number up to 50; other identifiers up to 100 each. To set or replace a non-null student government ID, send `governmentIdConsent:true` in the same edit. Consent is input only. |
| `studentMobile`, `studentEmail` | Phone and email rules above. |
| `fullName`, `dobInWords`, `photoDocumentId` | Response only. Update the photo through the document API. |

## Address

Example: `PUT /sections/address` changes the flag and latitude without removing the other address fields.

```json
{"version":2,"data":{"permanentSameAsCurrent":false,"mapLatitude":0,"currentCountry":"IN"}}
```

- Current address: `currentLine1`, `currentLine2` (200 each), `currentCity`, `currentDistrict`, `currentState`, `currentCountry` (100 each), `currentPinCode` (12).
- Permanent address: `permanentLine1`, `permanentLine2`, `permanentCity`, `permanentDistrict`, `permanentState`, `permanentCountry`, `permanentPinCode` use the same limits. `permanentSameAsCurrent` is a non-null boolean. It changes what is required, not the stored permanent values.
- `residenceType`: `OWN`, `RENTED`, `HOSTEL` or `OTHER`. `urbanRural`: `URBAN` or `RURAL`. `mapLatitude` ranges from −90 to 90 and `mapLongitude` from −180 to 180. Values must fit six decimal places without rounding.
- `alternateContactNumber` and `familyEmail` are editable. `primaryContactMobile` is read from the primary family contact and cannot be edited here.

## Parents, guardians and pickup people

[FamilySectionServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/FamilySectionServiceImpl.java) treats each supplied list as the **complete membership** of that list. Omit the list to leave it alone. For example, `PUT /sections/parents` below updates only the emergency contact:

```json
{"version":3,"data":{"emergencyContact":{"name":"Meera Singh","relation":"Aunt","phone":"9876543211"}}}
```

| Field | Rules |
|---|---|
| `parents` | Nonempty array when supplied. Include every contact to retain, identified by a unique `relationship` from the [creation list](student_directory.md). Omitted contacts are removed. Existing contacts keep omitted fields. Each needs `fullName` (200). Exactly one must be `primary:true` with a `mobile`. A guardian can be primary. |
| Contact details | `email`, `qualification` (list code), `occupation` (100), `organisationDesignation` (200), `annualIncome` (text, 100), `governmentId` (100), `addressText` (500), `custodyNote` (5000), `preferredLanguage` (30), `preferredChannel` (`SMS`, `APP`, `EMAIL`, `WHATSAPP`). `primary`, `feePayer` and `canPickup` are independent, non-null booleans. |
| `pickupPersons` | Array of `{id, name, relation, phone}`. Omit `id` for a new person. Include each existing ID once to retain that person. An unknown or repeated ID is invalid. `name` is required (200), `relation` allows 50. `[]` removes all pickup people. |
| `emergencyContact` | Object with `name` (200), `relation` (50) and `phone`. Individual fields can be saved separately. All three are needed for completion. |

The lists and emergency object cannot themselves be null. A caller without `rbac:manage` cannot set a custody note or remove a contact that has one. A rejected edit rolls back the whole family save.

## Previous institution

Example: `PUT /sections/previous-institution` can record a transfer before the certificate arrives.

```json
{"version":4,"data":{"firstTimeAdmission":false,"institutionName":"River School","lastYearAttended":"2025"}}
```

`firstTimeAdmission` accepts true, false or null (unanswered). With false, completion requires `institutionName` (200), `boardOrUniversity` (list code), `lastClassCompleted` (100) and `lastYearAttended` (text, 20). Above the first active level it also requires `tcNumber` (50) and `tcDate`. The separate `PREVIOUS_SCHOOL` document rule depends only on the false answer, not on class level.

Other editable fields: `addressCity` (300), `mediumOfInstruction` (list code), `lastResult` (100), `reasonForLeaving` (500), `languagesStudied` (300), `registrationNumber` (100), `achievements` (5000), `coCurricularInterests` (500) and `learningSupportNote` (5000). `entranceScore` is read-only here.

## Completion and registration readiness

`GET /completion` requires directory view access. [ProfileCompletionServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/ProfileCompletionServiceImpl.java) reads `sd_completion` and checks current document rules and expiry. `200` example for a caller who can only read personal details:

```json
{"completionPercent":43,"readyForRegistration":false,"sections":{"personal":{"percent":80,"missingItems":["Nationality"]}},"missingItems":["Nationality"]}
```

[ProfileRequirements](../../../../backend/src/main/java/com/student/management/students/validation/ProfileRequirements.java) calculates a weighted average: `(30 × Personal + 10 × Address + 25 × Parents + 10 × Previous + 15 × Documents) / 90`. Use the section percentages and round the result to the nearest integer. For example, 80% Personal, 57% Parents and zero in the other three sections gives 43%.

Health is optional. Only authorized readers see `sections.health`; its own checklist never affects the overall score, top-level `missingItems` or registration. Address requires line one, city, state, PIN and country, plus district for India (`India`, `IN`, `IND`). Permanent details count only when different. Only verified, unexpired required documents count.

The overall result includes restricted sections. `sections` and `missingItems` include only readable details. An empty visible list does not prove readiness. Use `readyForRegistration`; incomplete results are capped at 99%.

Missing required custom answers cap the host section at 99%. The Custom tab shows the proportion of required questions answered when any are required. It adds no weight, but missing answers there block readiness. Retired fields no longer count.

## History and possible siblings

Health history masks old values, new values and reasons. The query excludes counselling notes before pagination unless the caller also holds `student:health:counselling`. See [Health access and examples](student_health.md).

Both calls take `page` and `size` using the [shared limits](README.md). Neither accepts a body.

- `GET /history` needs at least one readable section. [StudentHistoryServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StudentHistoryServiceImpl.java) filters `sd_change_log` by section and custody access **before** paging. Returns `200` with newest changes first: `section`, `fieldCode`, `oldValue`, `newValue`, `reason`, `changedBy`, `changedAt`. The previous institution uses history code `previous`. Document entries record status changes; use file versions for rejection details. Lifecycle status history is stored separately.
- `GET /siblings` needs parents read access. [StudentRepository](../../../../backend/src/main/java/com/student/management/students/repository/StudentRepository.java) matches a father or mother mobile on both profiles in this school. The student and pseudonymised records are excluded. `200` returns a page ordered by full name then ID with `id`, `studentCode`, `fullName`, `standardId` and `status`. These are suggestions, not saved links.

[ProfileMapper](../../../../backend/src/main/java/com/student/management/students/mapper/ProfileMapper.java) masks sensitive values in section responses and history. `governmentId`, `pen` and `apaar` show at most the last four characters; short identifiers are fully hidden. Religion, social category, minority status, blood group, special needs and type, income, custody and learning support notes use `********`. Unauthorized callers do not receive custody notes. Omit unchanged sensitive fields: an exact mask is ignored and a different mask is invalid. Masking is not storage encryption.

## Reveal one sensitive value

`POST /api/v1/{slug}/students/{id}/reveal` takes one [field code](../../../../backend/src/main/java/com/student/management/students/dto/request/RevealRequest.java), for example `{"fieldCode":"governmentId"}`. A successful `200` returns only `fieldCode` and `value` with `Cache-Control: private, no-store`. Each disclosure writes a `REVEAL` event with the actor, student, time, section and field code, never the value. Section reads and history remain masked.

Use the exact sensitive Personal or Health text field name, `learningSupportNote`, `parents.<RELATIONSHIP>.annualIncome`, `parents.<RELATIONSHIP>.governmentId`, `parents.<RELATIONSHIP>.custodyNote` or `custom.<code>` for an active sensitive custom field. See the [accepted fields](../../../../backend/src/main/java/com/student/management/students/service/impl/StudentRevealServiceImpl.java). This is not a document download or a general property lookup.

`student:reveal` and read access to the field's section are both required. Counselling also needs `student:health:counselling`; custody needs `rbac:manage`. Missing permission or suspension returns `403`. Blank, over-80-character or unsupported field codes return `400`. An unavailable student, contact, custom field or missing value returns `404`. See [reveal API and rollback tests](../../../../backend/src/test/java/com/student/management/students/api/StudentRevealApiTest.java).

## Preview and PDF downloads

From All Students or Student Profile, choose the sections to include. [StudentReportController](../../../../backend/src/main/java/com/student/management/students/controller/StudentReportController.java) requires `student:export` and read access to at least one relevant section. Reports use saved values, not unsaved edits or suggested answers. A suspended school retains read access.

- `GET /preview?sections=personal,parents` returns UTF-8 HTML. Show it in a sandboxed frame. `GET /download?sections=personal,parents` uses the same layout and returns `student-profile.pdf`. Each request reads a fresh snapshot, so edits between requests may change the result.
- Omit `sections` for all readable sections. Valid names are `personal`, `address`, `parents`, `previous-institution` (also `previous`), `documents`, `custom` and `health`. Empty or unknown names return `400`. Unreadable sections are excluded. Active custom questions follow the fixed fields. Documents show checklist details, not original files. Health includes the latest measurement, not the full history.
- `GET /emergency-card` returns `emergency-card.pdf` with the student name and only the permitted details: photo and blood group from Personal, emergency contact from Parents and allergies from Health. The card has no section selector. A sensitive photo also requires reveal permission.
- All three return `200` with `private, no-store`. Missing permission or no permitted sections returns `403`. A missing, pseudonymised or foreign student returns `404`. Both PDF routes share five attempts per school and user in a rolling minute per server instance. A `429` includes `Retry-After` in seconds. Preview does not consume this allowance.

[StudentReportServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StudentReportServiceImpl.java) records `PREVIEW`, `DOWNLOAD` or `EMERGENCY_CARD` in `sd_access_log` before delivery. No generated report is stored. `student:reveal` allows unmasked values in reports only within readable sections. Each exposed sensitive field is audited without its value. Sensitive document metadata uses the existing document checklist audit. Custody and counselling restrictions still apply. Ordinary section responses remain masked.

[Report API tests](../../../../backend/src/test/java/com/student/management/students/api/StudentReportApiTest.java) · [Photo tests](../../../../backend/src/test/java/com/student/management/students/api/StudentDocumentApiTest.java) · [Concurrent limit tests](../../../../backend/src/test/java/com/student/management/students/security/ReportDownloadLimitTest.java)

## Test coverage

[Partial saves, permissions, masking, history and siblings](../../../../backend/src/test/java/com/student/management/students/api/StudentProfileApiTest.java) · [Household changes and rollback](../../../../backend/src/test/java/com/student/management/students/api/StudentFamilyApiTest.java) · [Completion and transfer requirements](../../../../backend/src/test/java/com/student/management/students/api/StudentCompletionApiTest.java) · [Scoring rules](../../../../backend/src/test/java/com/student/management/students/validation/ProfileRequirementsTest.java) · [Query counts](../../../../backend/src/test/java/com/student/management/students/api/StudentQueryBudgetApiTest.java)
