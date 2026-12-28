# Production storage for student documents

[How the current backend works](README.md) · [Document API](../../architecture/api_design/student_documents.md)

**This is a deployment plan, not a description of a live cloud integration.** The backend currently implements local file storage only. Creating a bucket or setting environment variables alone will not enable production uploads.

## Where the data goes

In this design, Neon hosts PostgreSQL. A separate private bucket on Amazon S3 or Cloudflare R2 holds the files. R2 supports an S3-compatible API. Choose one provider; the application does not need both.

```text
Staff application ── HTTPS ──> Spring Boot on the application host
                                 │                         │
                        JDBC over TLS              HTTPS through storage SDK
                                 │                         │
                                 ▼                         ▼
                         Neon PostgreSQL           Private S3 or R2 bucket
                         File row 901              PDF bytes
                         storage_key = K           Object name = K
```

For example, `K` might be `org/12/student/301/85/ab9fa807-a2ee-4f1d-826f-4807690ef7b1`. Java stores that text in the database and uses the same text to fetch the object. Neon does not need bucket credentials. The bucket does not need database access.

This lets one backend instance receive the upload and another serve the download, even after a redeploy. Files on a temporary application disk cannot provide that guarantee.

## What is ready and what is missing

| Area | Current implementation | Required for production |
|---|---|---|
| HTTP API | Upload, review, versions, access checks and a 2 MB file limit. | Preserve the API. Allow the multipart request through the gateway, including form overhead. |
| Database | The [directory](../../../../backend/src/main/resources/db/migration/V7__student_directory.sql) and [document](../../../../backend/src/main/resources/db/migration/V12__student_documents.sql) migrations define metadata. | The deployment owner must confirm the migration state of the target database. A file in Git is not proof of deployment. |
| File storage | [FileStorage](../../../../backend/src/main/java/com/student/management/students/storage/FileStorage.java) and [LocalFileStorageImpl](../../../../backend/src/main/java/com/student/management/students/storage/impl/LocalFileStorageImpl.java). | Add a compatible SDK, cloud implementation, configuration checks and integration tests. |
| Download | [DocumentTransferServiceImpl](../../../../backend/src/main/java/com/student/management/students/service/impl/DocumentTransferServiceImpl.java) issues five-minute application tickets. | Continue to serve files through the backend, not a public object URL. |
| Sensitive data | Access controls and audit records exist. [SensitiveTextConverter](../../../../backend/src/main/java/com/student/management/students/crypto/SensitiveTextConverter.java) passes values through unchanged. | Verify storage encryption, implement sensitive-field encryption and plan malware scanning separately. |

The local provider is disabled in `prod`. The transfer service accepts `Optional<FileStorage>`, so the application may start and return a checklist without a working provider. Storage operations then fail internally with `Private document storage is not configured.` A successful login or health check is not a storage test.

## Choose the provider and isolate environments

- Compare data residency, latency from the backend, recovery options, storage cost, request charges and download traffic. For R2, verify the required S3 operations with the chosen SDK. No provider is selected yet.
- Use separate private buckets and database environments for staging and production. Within an environment, use a shared bucket with school prefixes such as `org/12/` and `org/25/`. A prefix organizes objects; it does not authorize a request.
- Block public access. On S3, enable Block Public Access. On R2, keep public development URLs and public custom domains disabled. The browser does not need direct access to the bucket.
- Give the backend only the access it needs to create and read document objects and clean up failed uploads. Separate administration and bulk recovery permissions. Verify the provider's permission scope. Never put credentials in the frontend or Git.

## Configure the two backend connections

**PostgreSQL:** use the existing Spring datasource and JDBC driver. The deployment owner should verify the environment, TLS, connection pool limits and migration permissions. [Production configuration](../../../../backend/src/main/resources/application-prod.yml) defaults to Flyway enabled, Hibernate `validate` and SQL initialization `never`. Flyway manages schema changes; Hibernate checks the mapping.

**Bucket:** [application.yml](../../../../backend/src/main/resources/application.yml) already declares these `storage.s3` properties. The future adapter must read them. Configure them on the backend host, with secrets in the deployment secret manager.

| Variable | Purpose |
|---|---|
| `STORAGE_S3_BUCKET` | Exact private bucket name for the environment. A configuration default does not create a bucket. |
| `STORAGE_S3_REGION` | Actual AWS region, or typically `auto` for R2. Confirm SDK behavior. |
| `STORAGE_S3_ENDPOINT` | Use the SDK's standard regional endpoint for AWS where appropriate. For R2 use its S3 API endpoint, not a public file URL. |
| `STORAGE_S3_ACCESS_KEY` | Restricted service identity's key ID if using static credentials. |
| `STORAGE_S3_SECRET_KEY` | Matching secret, held only by the backend. Prefer a workload role or short-lived credentials where supported. |

Do not confuse these three values: a **storage key** locates a file, **provider credentials** allow the backend to use the bucket, and a **ticket** lets an authenticated user fetch one file for five minutes. Only the application link containing the ticket goes to the browser.

## Implement the cloud adapter

Keep the existing `FileStorage` interface. A future implementation, for example `S3FileStorageImpl`, would replace disk operations with SDK calls. That class does not exist yet.

| Method | Required behavior |
|---|---|
| `put(key, content)` | Create a private object under exactly this key. Verify conditional creation so an existing object cannot be overwritten. |
| `read(key)` | Fetch the object, close the response stream and return the bytes. Distinguish a missing object from a provider outage. |
| `discard(key)` | Clean up only the new key from a failed upload. Track cleanup failures. Do not remove accepted historical versions. |
| `purge(key)` | Remove an expired object's bytes after the profile scrub commits. Treat an absent object as success and throw on failure so the retention job can retry. |

Register exactly one cloud provider in production. Reject incomplete configuration before enabling uploads. Do not silently fall back to disk. Bound SDK timeouts and retries because the current upload holds a student lock and a database transaction while writing the file.

Keep the application's SHA-256 checksum. An object `ETag` is not a substitute. The school's `storageBytes` sums file rows; provider billing may include additional backup versions and unreferenced objects.

Verify TLS and encryption at rest. Plan key management and migration of existing sensitive plaintext fields separately. Define how files stay unavailable until a malware scan succeeds. Current format checks do not provide this protection.

## Follow a production request

**Upload:** the backend checks the caller, file and student revision. It obtains document ID 85, generates `K` and writes the bytes to the bucket. It saves row 901 with `K`, size, checksum and status in PostgreSQL. After history, completion and the transaction commit, the client receives `201` and a `Change` receipt, not a bucket URL.

**Checklist and review:** read metadata from PostgreSQL without fetching every file. Reviewing a copy changes its metadata; it does not upload the PDF again.

**Download:** the user requests file 901 and receives an application link. The authenticated follow-up request checks the ticket and current access. The backend reads `K` from PostgreSQL, fetches the bytes from the bucket, verifies the checksum, records access and sends an attachment. A direct pre-signed object URL would change when permissions can be checked and what the application can audit. It is not part of this plan.

## Move existing files safely

Changing providers does not copy any files. Do not migrate disposable test data. For approved files that must be preserved, the deployment owner should:

- Back up both stores and pause uploads during the transfer to avoid missing a new version.
- Build an authorized inventory of current and historical versions by school, key, size and checksum. Investigate missing files before switching. Keep personal data and filenames out of logs.
- Copy each `<local root>/<K>` to object `K`. Do not include the root or bucket name in the object key. With the same metadata and keys, moving the bytes alone does not require rewriting file rows.
- Verify counts, sizes and SHA-256 values of downloaded copies. Test both old and current copies through the application before resuming uploads.
- Protect the source backup through the recovery window. If new uploads arrived after switching, reconcile them before reverting. Enabling local storage in production is not a rollback plan.

## Recover from partial failures

PostgreSQL and the bucket do not share a transaction. Test each case in an isolated environment before rollout.

| Failure | Response |
|---|---|
| Bucket write fails | Roll back database changes. Do not return success. Keep the previous file current. |
| Bucket write succeeds, database rolls back | The existing callback attempts `discard(K)`. The adapter must support this. |
| Crash, timeout or failed cleanup | Compare the application history and authorized inventory before retrying or removing anything. An object without a row may need cleanup after a grace period and review. Automated reconciliation is not implemented. |
| Missing object or wrong checksum | Do not serve a different copy. Alert the operator, restore the correct version and verify the checksum. A database backup alone cannot recover the bytes. |
| Expired ticket | Request another application link. No file transfer or replacement is needed. |

## Release checklist

- [ ] Use synthetic staging data. Check PDF, JPEG and PNG round trips, exactly 2 MB, one byte over (`413`) and invalid content.
- [ ] Verify school isolation, sensitive access, suspended writes, wrong user, wrong file, ticket expiry and audit records. Confirm anonymous bucket access is blocked.
- [ ] Reject, replace and verify a file, then download the original. Concurrent writes with the same revision must produce one success and one `409`.
- [ ] Upload on one instance, download on another and repeat after redeployment. Test a missing provider and an outage.
- [ ] Test rollback, cleanup failure and backup restoration. Monitor errors, latency and storage usage without logging tickets, credentials, filenames or contents.
- [ ] Approve encryption, scanning and retention. Provider versioning is separate from application history. Do not let a bucket lifecycle rule remove files still referenced by the application. Verify [three-year post-exit cleanup](../../architecture/01_student_directory_design.md#49-retention-job-3-years-after-exit) with the production adapter, including provider versions and backups.

The [current API tests](../../../../backend/src/test/java/com/student/management/students/api/StudentDocumentApiTest.java) exercise local storage. They are not evidence of a working cloud deployment.
