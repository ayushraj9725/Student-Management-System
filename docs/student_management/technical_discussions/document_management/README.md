# How student documents work

[Student API reference](../../architecture/api_design/README.md) · [Production storage setup](production_storage.md)

Think of a school office with a register and a filing cabinet. The register says which student owns a certificate, who checked it and where to find it. The cabinet holds the paper. When a staff member asks for the certificate, the office checks their permission before handing it over.

In this system, **the database is the register, file storage is the cabinet, and the Spring Boot backend is the office**. PostgreSQL does not fetch the PDF. Java talks to both systems.

```text
Staff application ── authenticated HTTP ──> Spring Boot
                                            ├── JPA / Hibernate / JDBC ──> database: details and storage key
                                            └── FileStorage ─────────────> local folder: actual file bytes
```

Today the backend stores files on its own machine in development and tests. The production plan replaces that folder with a private bucket. The examples below describe the running API, not a finished user interface. IDs, dates and names are examples.

## Open the checklist

A registrar opens student `301` at `demo-school`. The application sends `GET /api/v1/demo-school/students/301/documents`. Here is part of the response:

```json
{
  "version": 1,
  "items": [
    {"type": {"id": 7, "name": "Birth certificate"}, "required": true, "status": "PENDING"}
  ]
}
```

The school has a **type** called Birth certificate. Student 301 does not have a file for it yet. That is why the first upload uses `type.id`, not a document or file ID. The `version` tells the server which student profile the registrar saw.

[DocumentTypeServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/DocumentTypeServiceImpl.java) provides seven defaults. Photo and Birth certificate are required. Previous marksheet, Address proof and Parent ID proof are optional. Parent ID proof is sensitive. Transfer certificate is required when `firstTimeAdmission=false`. Category certificate is required only when `categoryBenefitClaimed=true`, not just because a social category was selected.

A manager can change these [school settings](../../architecture/api_design/school_settings.md). [DocumentRules](../../../../backend/src/main/java/com/student/management/students/validation/DocumentRules.java) applies them to each student. Staff can create the student before collecting any files.

## Follow an upload through the code

The registrar selects `birth.pdf`. The application sends `POST /api/v1/demo-school/students/301/documents/7/files` as `multipart/form-data`. This lets the request carry the file and form fields together. It sends `file` and `version=1`, optionally `documentNumber`, `issueDate` and `expiryDate`.

| Layer | What happens to this request? |
|---|---|
| [Controller](../../../../backend/src/main/java/com/student/management/students/controller/StudentDocumentController.java) and [request DTO](../../../../backend/src/main/java/com/student/management/students/dto/request/DocumentRequest.java) | The school must have the Student application. The controller receives an `Upload` object and calls the service. It does not write the file. |
| [StudentDocumentServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/StudentDocumentServiceImpl.java) | Gets the school and user from the verified request context. Checks the slug, write permission and suspension. The client cannot select another school by changing the URL. |
| [DocumentUpload.validate](../../../../backend/src/main/java/com/student/management/students/validation/DocumentUpload.java) | Checks dates, name, size, extension and bytes. PDFBox parses PDFs. ImageIO decodes JPEG and PNG images. Renaming a different file to `.pdf` is not enough. This is not a virus scan. |
| Student and type repositories | Lock this school's student and compare version 1. A stale edit returns `409`. Check that type 7 is active and the user may access it. |
| [DocumentWorkflowServiceImpl.upload](../../../../backend/src/main/java/com/student/management/students/service/impl/DocumentWorkflowServiceImpl.java) | Finds or creates the single record for student 301 and type 7. Suppose its ID is 85. Sets its status to `UPLOADED`. |
| [DocumentTransferServiceImpl.store](../../../../backend/src/main/java/com/student/management/students/service/impl/DocumentTransferServiceImpl.java) | Creates a random storage key, calls `put(key, bytes)`, then saves the file details and checksum. Suppose this file row gets ID 900. |
| `DocumentWorkflowServiceImpl.finish` and [DocumentMapper](../../../../backend/src/main/java/com/student/management/students/mapper/DocumentMapper.java) | Record the change, refresh completion, flush pending database writes and build the response with the new profile version. The transaction must commit before the client gets success. |

The limit is **2 MB per file (2,097,152 bytes)**. One extra byte returns `413`. The `3MB` request limit in [application.yml](../../../../backend/src/main/resources/application.yml) allows room for the other form fields. Invalid file content or dates return `400`.

## Find the file on disk

The server builds `org/{organizationId}/student/{studentId}/{documentId}/{random UUID}`. For school 12, the result might be:

```text
Root: <user.home>/.student-management/documents
Key:  org/12/student/301/85/b2e63776-dfdd-4a29-a86a-c5958d405c10
Path: <root>/org/12/student/301/85/b2e63776-dfdd-4a29-a86a-c5958d405c10
```

[LocalFileStorageImpl](../../../../backend/src/main/java/com/student/management/students/storage/impl/LocalFileStorageImpl.java) runs under `dev` or `h2`, never `prod`. `user.home` belongs to the account running Java, not the person using the browser. `storage.documents.root` can override the root. The document API tests use a temporary directory.

The storage key is a private address, not a password or public link. Its last component is a random UUID, **not** the numeric file ID. Java needs the key before the database assigns file ID 900. It creates a new file without overwriting an existing one. The original name, `birth.pdf`, is stored separately for download.

## Understand `return Change`

[DocumentResponse.Change](../../../../backend/src/main/java/com/student/management/students/dto/response/DocumentResponse.java) is a receipt, not another table. In `mapper.change(student.getVersion(), file.getStudentDocumentId(), version)`, the first argument is a number. The last argument, despite its local name `version`, is a `FileVersion` object. Spring returns JSON. Here is a shortened `201 Created` response:

```json
{
  "version": 2,
  "documentId": 85,
  "file": {
    "id": 900, "current": true, "fileName": "birth.pdf",
    "contentType": "application/pdf", "sizeBytes": 145000,
    "status": "UPLOADED", "uploadedBy": 42, "uploadedAt": "2026-12-10T10:00:00+05:30"
  }
}
```

| Value | What it identifies | Where to use it next |
|---|---|---|
| `type.id = 7` | A school checklist item | Upload the first or replacement file. |
| `documentId = 85` | This student's birth certificate across all uploads | Review the current copy or list its history. |
| `file.id = 900` | One specific copy | Request a link for that copy. |
| `version = 2` | The student's latest profile revision | Submit the next edit. Never calculate it yourself. |

The receipt includes neither the PDF nor a storage key or download ticket.

## What the database remembers

[Repositories](../../../../backend/src/main/java/com/student/management/students/repository) look up rows within the school. [Entities](../../../../backend/src/main/java/com/student/management/students/entity) map Java fields to columns. Hibernate generates SQL and JDBC sends it to the database. New rows use `save`. For rows loaded in the transaction, Hibernate also detects changes made through setters. That is why you do not see `save()` after every change.

| Table | What it records |
|---|---|
| `sd_document_type`, `sd_document_policy` | School requirements, sensitivity and whether a second reviewer is required. |
| `sd_student_document` | One row for student 301 and type 7: document 85, current status, number, dates and verification. |
| `sd_document_file` | One row per upload, including `student_document_id`, `storage_key`, original name, size, SHA-256 checksum, uploader, review and `is_current`. |
| `sd_change_log`, `sd_access_log` | Changes to document status; separate records for sensitive reads, link requests and downloads. |
| `sd_completion`, `sd_student` | Section scores, overall progress and registration readiness. A photo also updates `sd_personal.photo_document_id`. |

The [directory migration](../../../../backend/src/main/resources/db/migration/V7__student_directory.sql) defines the original tables. The [document migration](../../../../backend/src/main/resources/db/migration/V12__student_documents.sql) adds policies, rules, review details and defaults. Neither migration copies file bytes.

## Reject, replace and verify

Assume no other edits occur. Reviews use `PUT /api/v1/demo-school/students/301/documents/85/status` and return `200` with a `Change` receipt.

| Action | Request | Returned version | Result |
|---|---|---|---|
| Upload | Type 7, version 1 | 2 | File 900 is `UPLOADED`. |
| Reject | `{"version":2,"status":"REJECTED","reason":"Scan unclear"}` | 3 | File 900 is `REJECTED`. A blank reason is invalid. |
| Replace | Type 7, version 3 | 4 | File 901 has a new key. File 900 keeps its reason and becomes `current=false`. |
| Verify | `{"version":4,"status":"VERIFIED"}` | 5 | File 901 is `VERIFIED` with `reviewedBy` and `reviewedAt`. |

Review requires document update permission and an unexpired upload. The uploader may verify unless the school sets `separateReviewer=true`. Sensitive files also require `student:reveal`. Without it, the checklist can show status but hides the file details and document ID.

If only Photo and Birth certificate are required, one verified document gives 50% for Documents. Both give the full Documents weight (15 of 90). Photo accepts only JPG/JPEG or PNG up to 2 MB. [ProfileCompletionServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/ProfileCompletionServiceImpl.java) checks the other mandatory sections for registration, excluding Health. The certificate is valid through `expiryDate`. On the next day an uploaded or verified current copy reads as `EXPIRED`, without waiting for a scheduled job.

## View details or download a copy

The following paths start at `/api/v1/demo-school/students/301/documents`. Every request needs authentication.

| Action | Request | Result |
|---|---|---|
| View checklist | `GET` on the base path | Details only, no file bytes. |
| See versions | `GET /85/files?page=0&size=20` | Newest first: 901, then 900. Both count toward `storageBytes`. |
| Request file 901 | `GET /85/files/901` | A JSON `Link` with `url` and `expiresAt`. |
| Fetch that URL | `GET /85/files/901/content?ticket=<ticket>` | PDF bytes as an attachment, using the original name. |

**At 10:00**, `issue()` creates a random ticket. The `DOCUMENT_LINK` entry stores a hash of `fileId:ticket`, not the raw ticket. The returned URL points to the backend, not the bucket.

**At 10:02**, `redeem()` checks the current permission, caller, school, student, file and time using the [access log](../../../../backend/src/main/java/com/student/management/students/repository/StudentAccessLogRepository.java). It checks the key prefix, reads the bytes and compares their SHA-256 fingerprint. A mismatch stops delivery. On a match, it records `DOCUMENT_DOWNLOAD` and the controller sends an attachment with `private, no-store`. The log does not prove the user opened the file.

**At 10:05**, the ticket returns `404`. Request a new link; the file still exists. Until expiry the same authorized user may reuse the link for the same copy. `expiresAt` is unrelated to the certificate's `expiryDate`. There is no inline preview endpoint. A future viewer could display the authenticated download response.

## What if saving fails halfway?

A database rollback does not undo a disk write. After a successful `put`, the transfer service registers a callback to discard only the new key on rollback. The previous version remains intact. A crash or failed cleanup can leave an extra file. The [production guide](production_storage.md) explains recovery.

To trace these examples, start with [StudentDocumentApiTest](../../../../backend/src/test/java/com/student/management/students/api/StudentDocumentApiTest.java) for replacement, download tickets, rollback and concurrent writes, and [DocumentSettingsApiTest](../../../../backend/src/test/java/com/student/management/students/api/DocumentSettingsApiTest.java) for school rules.
