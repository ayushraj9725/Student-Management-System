# Student documents

[API index and errors](README.md) · [School settings](school_settings.md) · [How storage works](../../technical_discussions/document_management/README.md) · [Production plan](../../technical_discussions/document_management/production_storage.md)

Base path: `/api/v1/{slug}/students/{id}/documents`. Use the **type ID** for an upload, the **document ID** for a review and the **file ID** for one particular copy. Do not build a storage path in the client.

[StudentDocumentController](../../../../backend/src/main/java/com/student/management/students/controller/StudentDocumentController.java) → [StudentDocumentService](../../../../backend/src/main/java/com/student/management/students/service/StudentDocumentService.java) → [StudentDocumentServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StudentDocumentServiceImpl.java). Request types are in [DocumentRequest](../../../../backend/src/main/java/com/student/management/students/dto/request/DocumentRequest.java). [DocumentMapper](../../../../backend/src/main/java/com/student/management/students/mapper/DocumentMapper.java) builds [DocumentResponse](../../../../backend/src/main/java/com/student/management/students/dto/response/DocumentResponse.java) objects.

## Access rules

- Read: `student:documents:read`, `student:documents:update`, `student:read` or `student:update`. Upload and review: `student:documents:update` or `student:update`. Managing school settings alone is not enough.
- Sensitive types also require `student:reveal`. Without it, the checklist shows type, requirement and status but hides `documentId` and `file`. Accessing a sensitive file or changing it without reveal permission returns `403`.
- Each call verifies the school and student. A document must belong to that student and a file must belong to that document. Unavailable resources return `404`. A suspended school cannot upload or review.

## Get the checklist

`GET /api/v1/demo-school/students/301/documents` → `checklist` → `200 Checklist`. No request body. Example with one item shown:

```json
{
  "version":1,
  "items":[{
    "type":{"id":7,"name":"Birth certificate","requirement":"M","conditionCode":null,
            "conditionNote":null,"sensitive":false,"active":true,"sortOrder":2,"version":0,"studentPhoto":false},
    "required":true,"documentId":null,"status":"PENDING","file":null
  }]
}
```

Use the outer `version` for the next student write. The inner `type.version` is only for editing school settings. [DocumentRules](../../../../backend/src/main/java/com/student/management/students/validation/DocumentRules.java) resolves `required` for this student. The list includes active types and retired types with an existing record, ordered by type sort order then ID. Do not offer uploads or reviews for retired types.

| Status | Meaning and next action |
|---|---|
| `PENDING` | No document yet. Upload against `type.id`. |
| `UPLOADED` | The current file awaits review. |
| `VERIFIED` | Accepted. Counts toward completion if required. |
| `REJECTED` | Read `file.rejectionReason` and upload a replacement. |
| `EXPIRED` | The current uploaded or verified copy is past `expiryDate`. Replace it. Expiry is evaluated on read, not by deleting the file. |

## Upload or replace a file

`POST /api/v1/demo-school/students/301/documents/7/files` → `upload`. Send `multipart/form-data` with the following `Upload` fields. Do not send JSON or a Base64 string.

| Part | Required | Example and validation |
|---|---|---|
| `version` | Yes | `1`, the latest nonnegative student version. |
| `file` | Yes | One JPG, JPEG or PNG, at most **2 MB (2,097,152 bytes)**. Non-photo types also accept PDF, such as `birth.pdf`. |
| `documentNumber` | No | `BC-301`, up to 100 characters without control characters. |
| `issueDate` | No | `2025-03-01`, today or earlier. |
| `expiryDate` | No | `2030-03-01`, not earlier than the issue date. The document is valid through this date. A past expiry can make a new upload immediately expired. |

[DocumentUpload](../../../../backend/src/main/java/com/student/management/students/validation/DocumentUpload.java) checks the name, extension and file content. Names must have a stem and extension, be at most 255 characters and contain no path separators or control characters. PDFs must parse, have a page and be unencrypted. JPEG and PNG images must decode and may not exceed 64 million pixels. Malformed or mismatched files return `400`; one byte over the file limit returns `413`. The overall multipart request limit is 3 MB. These checks are not a malware scan.

When `type.studentPhoto` is true, use the [photo picker](../../../../frontend/src/components/students/StudentPhotoInput.jsx). Do not use the display name to identify the photo. A PDF upload or replacement returns `400` without changing the current photo or student version. An older PDF photo can be rejected or replaced but cannot be newly verified.

`201 Created` returns a `Change` receipt. It contains the updated student version, document ID and current `FileVersion`, not a file URL:

```json
{
  "version":2,"documentId":85,
  "file":{
    "id":900,"current":true,"fileName":"birth.pdf","contentType":"application/pdf",
    "sizeBytes":145000,"uploadedBy":42,"uploadedAt":"2026-12-10T10:00:00+05:30",
    "documentNumber":"BC-301","issueDate":"2025-03-01","expiryDate":"2030-03-01",
    "status":"UPLOADED","reviewedBy":null,"reviewedAt":null,"rejectionReason":null
  }
}
```

[DocumentWorkflowServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/DocumentWorkflowServiceImpl.java) keeps one [document](../../../../backend/src/main/java/com/student/management/students/repository/StudentDocumentRepository.java) per student and type. A replacement uses the same upload route and a fresh version. It keeps `documentId`, creates a new `file.id`, sets the old copy to `current=false` and resets review details. Resend any metadata needed on the new copy; it is not a partial edit. A photo also updates `photoDocumentId`.

## Verify or reject the current copy

`PUT /api/v1/demo-school/students/301/documents/85/status` → `review`. Send a JSON `Review` with a nonnegative student `version`, `status` and optional `reason`. Use **one** of the following alternatives for the uploaded copy:

```json
{"version":2,"status":"VERIFIED"}
```

```json
{"version":2,"status":"REJECTED","reason":"The date is unreadable. Please upload a clearer copy."}
```

Only `UPLOADED` and unexpired files can be reviewed. Rejection needs a nonblank reason, up to 500 characters. An invalid status, repeat review, unknown JSON field or missing rejection reason returns `400`. If `separateReviewer=true`, the uploader cannot verify their own file (`403`). The restriction is on verification, not rejection.

`200 OK` returns a `Change` with the updated `file.status`, `reviewedBy`, `reviewedAt` and, for a rejection, `rejectionReason`. Both upload and review lock the student, record a status change, refresh [completion](student_profiles.md) and return the new student version. A stale version returns `409`; reload the checklist and confirm the current copy before reviewing again.

## List versions and download

| Request relative to the base path | Service | Result |
|---|---|---|
| `GET /85/files?page=0&size=20` | `versions` | `200` page of `FileVersion`, newest file ID first. Use the [shared pagination limits](README.md). Historical copies keep their stored status. |
| `GET /85/files/900` | `link` | `200 Link` for that exact copy, with `Cache-Control: no-store`. This is JSON, not the file. |
| `GET /85/files/900/content?ticket=<ticket>` | `download` | `200` binary attachment. Use the returned URL and authenticate again. |

Example `Link` with a placeholder instead of a real ticket:

```json
{
  "url":"/api/v1/demo-school/students/301/documents/85/files/900/content?ticket=<ticket>",
  "expiresAt":"2026-12-10T10:05:00+05:30"
}
```

[DocumentTransferServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/DocumentTransferServiceImpl.java) grants access for **five minutes** to the same authenticated user, school, student and file. The ticket can be reused during that interval. Missing, invalid, mismatched or expired tickets return `404`. Current permissions are checked on every request. Request a fresh link when necessary. Do not log the URL.

The backend checks the private key prefix and file checksum before sending bytes. It returns the stored `Content-Type`, `Content-Disposition: attachment` with the original name, `Cache-Control: private, no-store` and `X-Content-Type-Options: nosniff`. The backend never returns the storage key. A checksum failure stops the download.

The [file repository](../../../../backend/src/main/java/com/student/management/students/repository/StudentDocumentFileRepository.java) stores metadata for every copy. [Access logs](../../../../backend/src/main/java/com/student/management/students/repository/StudentAccessLogRepository.java) distinguish sensitive metadata reads (`DOCUMENT_REVEAL`), ticket issuance (`DOCUMENT_LINK`) and content access (`DOCUMENT_DOWNLOAD`). Only a ticket digest is stored. Neither link issuance nor access proves the staff member read the document.

## Test coverage

[StudentDocumentApiTest](../../../../backend/src/test/java/com/student/management/students/api/StudentDocumentApiTest.java) exercises these flows through HTTP:

| Case | Test method |
|---|---|
| File format and size boundary | `checksContentAndInclusiveTwoMegabyteLimit` |
| Photo upload, rename and replacement | `photoFlagSurvivesRenameAndOnlyAllowsImagesIncludingOnReplacement` |
| Photo in a profile preview and emergency PDF | `printablePhotoUsesOnlyTheCurrentPermittedImage` |
| Review of older PDF photos | `legacyPdfPhotoCanBeRejectedButNotVerified` |
| Rejection, replacement, versions and audit | `rejectionAndReplacementPreservePriorFilesAndAudit` |
| Sensitive files, link and content access | `sensitiveAccessRequiresRevealAndTicketsAreBoundToCallerSchoolFileAndTime` |
| Review policy, expiry and readiness | `separateReviewerAndLiveExpiryAffectDirectoryHeaderAndRegistration` |
| Metadata, tenant and suspension checks | `invalidMetadataSchoolIsolationAndSuspensionPreventWrites` |
| Concurrent edits and rollback cleanup | `rollbackDiscardsOnlyNewBytesAndConcurrentEditsHaveOneWinner` |

[DocumentSettingsApiTest](../../../../backend/src/test/java/com/student/management/students/api/DocumentSettingsApiTest.java) covers conditional checklist changes. These tests use local storage, not a production bucket.
