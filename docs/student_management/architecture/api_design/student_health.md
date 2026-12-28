# Student health and measurements

A nurse can record the guardian's decision, update medical information and add a dated height or weight. A registrar can see that a student has a medical alert, but cannot read the condition that caused it.

Use the [shared authentication and error rules](README.md). All paths below start with `/api/v1/{slug}/students/{id}`. The server uses the authenticated school, not a school ID from the body.

## Routes and access

| Method and path | Controller → service | Permission | Success |
|---|---|---|---|
| `GET /sections/health` | `section` → `read` | `student:health:read` or `student:health:update` | `200` · masked `Section` |
| `PUT /sections/health` | `health` → `save` | `student:health:update` | `200` · saved `Section` with current version |
| `GET /sections/health/measurements` | `measurements` → `measurements` | Same as reading Health | `200` · page of `Measurement` |

- General `student:read` and `student:update` do not grant Health access. A suspended school can read but cannot save; `canUpdate` is false.
- `student:health:counselling` is an additional permission, not a substitute for Health access. Without it, `counsellingNote` and its history are absent, and even an attempt to clear the note returns `403`.
- [System templates](../../../../backend/src/main/java/com/student/management/config/CatalogAndTemplateRoleSync.java): `SCHOOL_ADMIN` receives all permissions. A new `MEDICAL_STAFF` template has general read, Health read and update, and counselling. A new `REGISTRAR` has student read, create, update and export, but no Health or reveal. A new `TEACHER` has no Student permissions. No staff member is assigned automatically. Review older non-admin templates separately: startup creates missing templates but does not rewrite existing ones.

## Read and save a section

First read `GET /sections/health`. Use the returned student `version` for the next save. The initial decision is `null`. The version is shared with other [profile edits](student_profiles.md), document changes and status changes.

Example `PUT /sections/health` after the guardian agrees:

```json
{
  "version": 1,
  "data": {
    "emergencyTreatmentConsent": true,
    "allergies": "Peanuts",
    "measurement": {"measuredOn": "2025-04-10", "heightCm": 138.5, "weightKg": 34}
  }
}
```

Example `200` response (selected data fields):

```json
{
  "version": 2,
  "section": "health",
  "label": "Health",
  "canUpdate": true,
  "data": {"emergencyTreatmentConsent": true, "allergies": "********", "medicalAlert": true}
}
```

`version` and `data` are required. Optional `reason` accepts up to 500 characters. Do not put medical details in a reason. Send only changed fields. Omitted fields keep their values. `null` or blank text clears a text field. An exact mask for an existing value is a no-op; do not copy the read-only `medicalAlert` into the request.

| Field in `data` | Input rule |
|---|---|
| `emergencyTreatmentConsent` | Boolean. `true` permits new or changed details and measurements. `false` records refusal; `null` removes the answer. Neither erases existing details or measurements. You can still clear details. |
| `hospitalDoctorName`, `hospitalDoctorPhone` | Name up to 200 characters. Phone up to 20 characters, normalized to 7–19 digits with an optional leading `+`. |
| `allergies`, `chronicConditions` | Up to 5,000 characters each. Either nonblank value sets the alert. Clear both to turn it off. Leave absent conditions empty rather than typing “none”. |
| `medication`, `vaccinationNote`, `visionHearingSpeech`, `supportPlan`, `dietaryRestrictions` | Text, up to 5,000 characters each. This route does not accept file uploads. |
| `disabilityType`, `disabilityPercent`, `disabilityCertificateDetails` | Type up to 500 characters, percentage as a decimal string from `"0"` to `"100"` (up to 20 characters), certificate text up to 5,000 characters. |
| `insuranceProvider`, `insurancePolicyNumber` | Text, up to 200 and 100 characters respectively. |
| `counsellingNote` | Restricted text, up to 5,000 characters. Omitted in the response if empty or not permitted. |
| `measurement` | One new observation per save. Omit to leave history unchanged. `null` is not a delete operation. |

Health is **optional** for schools and colleges. It never changes [profile completion](student_profiles.md), the overall missing list or registration readiness. Only authorized readers see `sections.health` in `GET /completion`. Its separate checklist shows 0% for unanswered consent and 100% for refusal. If consent is granted and Personal `specialNeeds` is `Y`, the three disability fields also count within Health. Consent alone then gives 25% of Health. A profile can be 100% complete in all three cases.

## Measurement history

Supply a `measuredOn` date between birth and today, inclusive. Send at least one of `heightCm` and `weightKg` as a positive JSON number up to 9999.9 with at most one decimal place. A new observation never replaces an older one, even on the same date.

`GET /sections/health/measurements?page=0&size=20` returns newest dates first, then highest measurement ID first. The defaults are page 0 and size 20; size must be 1–100. An empty page has `content: []`.

```json
{
  "content": [{"id": 71, "measuredOn": "2025-04-10", "heightCm": 138.5, "weightKg": 34.0}],
  "page": 0, "size": 20, "totalElements": 1, "totalPages": 1
}
```

Only authorized Health readers see these numbers. The section response does not embed the list. After a timeout, read the latest version and history before retrying an append.

## Errors and side effects

| Status | What to do |
|---|---|
| `400` | Check consent, types, field limits, date, measurements, unknown fields or pagination. |
| `401` / `403` | Sign in or check application access, Health permissions, counselling access and suspension. |
| `404` | Verify the school slug and student. Students outside the school or pseudonymised students are unavailable. |
| `409` | Reload the section. Someone saved a change against the same student version. |

The transaction saves `sd_health`, any new `sd_health_measurement`, `sd_student.medical_alert`, completion and change history together. A failure rolls them all back. `GET /history` masks Health values and reasons, and filters restricted records before counting and paging. [StudentSummary](module_interfaces.md) exposes only the alert as a health signal, not its cause. The registration interface excludes Health entirely.

**Storage limitation:** Masking protects API responses, not the database. [SensitiveTextConverter](../../../../backend/src/main/java/com/student/management/students/crypto/SensitiveTextConverter.java) currently passes text through unchanged. Consent, alert and measurements are stored as ordinary values. Use the [audited reveal endpoint](student_profiles.md#reveal-one-sensitive-value) for a single masked text field.

## Code and tests

- [StudentProfileController](../../../../backend/src/main/java/com/student/management/students/controller/StudentProfileController.java) accepts [ProfileRequest](../../../../backend/src/main/java/com/student/management/students/dto/request/ProfileRequest.java) and returns [StudentProfile](../../../../backend/src/main/java/com/student/management/students/dto/response/StudentProfile.java) responses.
- [StudentProfileServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StudentProfileServiceImpl.java) checks access and version. [ProfileSectionServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/ProfileSectionServiceImpl.java) delegates to [HealthSectionServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/HealthSectionServiceImpl.java). See [HealthFields](../../../../backend/src/main/java/com/student/management/students/validation/HealthFields.java) for validation and [ProfileMapper](../../../../backend/src/main/java/com/student/management/students/mapper/ProfileMapper.java) for masking.
- [HealthDetailsRepository](../../../../backend/src/main/java/com/student/management/students/repository/HealthDetailsRepository.java) and [HealthMeasurementRepository](../../../../backend/src/main/java/com/student/management/students/repository/HealthMeasurementRepository.java) scope reads by school and student. [StudentChangeLogRepository](../../../../backend/src/main/java/com/student/management/students/repository/StudentChangeLogRepository.java) filters history.
- [StudentHealthApiTest](../../../../backend/src/test/java/com/student/management/students/api/StudentHealthApiTest.java) covers permissions, schools, consent, completion, alerts, masking, history, validation, rollback, simultaneous edits and query counts. [TenantRbacAndEntitlementIntegrationTest](../../../../backend/src/test/java/com/student/management/iam/controller/TenantRbacAndEntitlementIntegrationTest.java) checks the IAM role and permission pickers.
