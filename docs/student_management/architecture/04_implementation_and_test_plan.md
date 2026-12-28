# Student Directory: Implementation and Test Plan

Based on docs 01 to 03 and the decisions below. We build in small steps. **After every step: build, test, review, fix, then only move on.**

## 1. Decisions taken
| Topic | Decision |
|---|---|
| Branch | `student_management` (new code only here; `dev_main` and Render stay untouched until we merge). |
| Institution type | `institution_type` (SCHOOL or COLLEGE) added to `organizations`. Existing tenants default to SCHOOL. |
| Old `students` table | Unused and useless, so it is removed by migration `V9` (`DROP TABLE IF EXISTS students`). The assistant never runs it; it runs only when you deploy. The new `sd_` tables replace it. |
| Documents | Object storage through a `FileStorage` interface. Local folder implementation first, S3 implementation when bucket details are ready (see open points). |
| Encryption | **Not active now.** Sensitive columns are saved as plain text, but every sensitive field already goes through one converter (`SensitiveTextConverter`) that today returns the value unchanged. Later we switch it to AES-256-GCM without changing tables or screens. Masking, reveal permission and reveal log work from day one. Existing data would need a one-time re-encrypt when we switch. |
| PDF | HTML template turned into PDF with **OpenHTMLtoPDF** (the usual Java approach), Unicode font bundled for Indian scripts. |
| Possible siblings | Same tenant, same father or mother mobile on both profiles. Other shared contacts do not imply a sibling relationship. |
| Academic ownership | Student records the class or course at admission. The tenant owner or academic manager will prepare and publish the year plan in Academic. Sections and teacher assignments are not student profile fields. |
| MFA | Later, in the login system. |
| Virus scan | Later. Version 1 checks file type and size only. |

## 2. Test approach (same for every step)
- **Unit tests** for rules (completion %, duplicate match, permission policy, converters).
- **Repository tests** on H2 for queries and constraints (what the existing suite does).
- **API tests** (MockMvc, real security chain): login as a role, call the endpoint, check status and body.
- **Tenant isolation test in every step:** a user of school A can never read or change a student of school B.
- **Permission test in every step:** each endpoint is called with and without its permission.
- **Real PostgreSQL check** for each migration (the PGlite script we used earlier, or a local PostgreSQL), because CI uses H2 and the earlier Render failure came from exactly that gap. A schema-validation run (`ddl-auto=validate`) must pass on it.
- Run the full backend suite at the end of each step; it must stay green (191 tests today).
- Each step ends with a short manual check by you (listed as "You check").

## 3. Steps
Each step is a small commit set; nothing starts before the previous step is green.

### Step 0: Branch and base
- Create `student_management` from `dev_main`. Commit the four docs.
- Confirm backend tests are green before we change anything.
- **Test:** full suite green (baseline).

### Step 1: Foundation
- Migration `V7`: add `institution_type`; create all `sd_` tables, indexes, constraints (every statement idempotent, nothing dropped).
- Entities and repositories for the tables (tenant-scoped base entity; repositories always take `organizationId`).
- New permissions in `PermissionCatalog`: `student:reveal`, and read/update for `personal`, `address`, `parents`, `previous`, `documents`, `health`. Default role mapping (principal, registrar, medical).
- `SectionPermissionPolicy`, `SensitiveTextConverter` (pass-through), masking helper, `StudentDirectoryApi` skeleton.
- **Tests:** migration on real PostgreSQL; backend starts with `validate`; policy table-test (every permission combination, Health excluded from `student:read`); converter and masking unit tests; a test that fails if any student repository method is not tenant-scoped.
- **You check:** Render deploy of the branch starts cleanly (migration ran, nothing else broke).

### Step 2: Student core
- Add Student (minimum fields), Student ID generation, list and search (starts-with name, contact mobile, admission number, filters, paging max 100), profile header, status change with history, duplicate check and override.
- Standards settings (list, add, deactivate) and default standards by institution type.
- **Tests:** create, validation errors, duplicate admission number returns 409, duplicate check match and no-match, override saved with reason, status history rows, edit with old `version` returns 409, tenant isolation, permissions, search speed sanity with 50,000 generated rows on PostgreSQL.
- **You check:** add a few students from Postman or a simple page.

### Step 3: Profile sections
- Read and save Personal, Address, Parents & Guardians (including emergency contact, fee payer and pickup persons), Previous institution.
- Change history with mandatory reason for name, date of birth, gender.
- Completion % per section and overall, missing-items list, `ready_for_registration`.
- Possible siblings view (shared father or mother number).
- **Tests:** each section saves and reloads; section absent without permission; guardian-only profiles; one primary contact with mobile; one record per relationship; change log rows with old and new values; reason required; completion numbers for known inputs; sibling suggestions only inside the same tenant.
- **Review:** [Step 3 gaps and fixes](../gap_and_bug_resolution/02_step_3_review.md) and [UI/UX planning](../ui_ux/01_flow_and_screen_planning.md). Review access, service responsibilities, typed data, safe logs and query counts, not only test results.
- **You check:** fill a full profile and watch the percent move.

### Step 4: Documents
- School settings: seven defaults plus custom types, activation, sensitivity, mandatory/optional/conditional. Transfer certificate applies when first-time admission is false; category certificate applies only on an explicit category benefit claim.
- Student photos: JPG/JPEG or PNG only, even after renaming the type. Other documents also allow PDF. Validate content and enforce 2 MB (2,097,152 bytes). Keep replaced versions subject to retention; count all stored versions in school usage.
- Document update permission allows upload and review. Self-verification is allowed unless the school requires another reviewer. Rejection requires a reason. Sensitive files also require `student:reveal`.
- Check the profile version on writes. Bind five-minute links to the caller, school, student and file; audit downloads. No document is required for creation. Only verified, unexpired required documents count towards the Documents weight (15 of 90) and registration readiness. Expiry dates are inclusive.
- `FileStorage`: local folder now; S3 implementation once the bucket is confirmed.
- **Tests:** wrong type or oversize rejected; file content check (a renamed `.exe` is refused); new upload keeps old version; verify requires permission; download link only for allowed users and other tenants get 404; completion reacts to mandatory documents.
- **You check:** upload a real PDF and photo.

### Step 5: Health
- [Health API](api_design/student_health.md): guardian consent, masked medical text, restricted counselling notes, dated height and weight history and the `medical_alert` flag. Health uses the shared student version, history and completion transaction.
- New system templates: registrar includes `student:export`, medical staff includes Health and counselling, and teachers have no Student access. Review existing non-admin templates separately. No automatic staff assignments.
- **Tests:** Health hidden for `student:read` holders; visible with health permissions; alert flag set and cleared; other modules' API returns the flag only. With all other sections complete, confirm 100% and registration readiness for unanswered consent, refusal and partially completed Health. Check both schools and colleges.
- **You check:** record consent, an allergy and a measurement. Confirm the registrar sees the alert but cannot read Health. Clear the allergy and check that the measurement remains.

### Step 6: Custom fields and lists
- [School settings](api_design/school_settings.md#custom-fields-and-lists): up to 20 active fields, four types, retirement without deletion and shared lists with school additions. [Section answers](api_design/student_profiles.md#custom-answers) follow the host section's permissions and the student version.
- **Tests:** race two requests for the last slot, refuse the 21st field, protect types and saved choices, retain answers after retirement, validate all four types and check tenant isolation, consent, masking, rollback, readiness and query counts.
- **You check:** add a required bus stop dropdown, save an answer and retire the field. Confirm it disappears from the form and completion checklist, but remains in the authorized history.

### Step 7: Preview and PDF
- HTML profile preview, PDF download, emergency card, section selection, access log, rate limit.
- **Tests:** sections without permission are not in the output; sensitive values masked unless reveal permission; every preview and download writes a log row; PDF opens and contains Hindi text correctly (font check).

### Step 8: Reveal, reports, retention
- Reveal endpoint and log, completion report, 3-year pseudonymise job.
- **Tests:** reveal needs permission and is logged; job on students with old and recent exit dates (only old ones change; running twice is safe; pseudonymised student cannot be opened or listed).

### Step 9: Screens and hardening
- React screens in the order of the steps above (can start after step 2 for the list and add pages).
- Full regression, security pass (tenant isolation across every endpoint), performance check, update docs.
- **Tests:** frontend component tests for list, add, profile tabs; end-to-end happy path; full backend suite.

## 4. Rules while building
0. **No database changes by the assistant.** No CRUD or migration is run against the shared Neon database. Migrations are only written as files; they run when you deploy. Tests use only local temporary databases (H2, PGlite).
1. One step at a time; stop at the end of each step for your review.
2. A failing test is fixed before moving on, never skipped.
3. Every migration is tested on real PostgreSQL before it is pushed (shared database lesson).
4. Nothing from this branch reaches `dev_main` until you approve a step.

## 5. Open points before step 1 and step 4
1. **Bucket.** The repo has no storage configuration (no bucket name, endpoint or keys), and Neon provides PostgreSQL only, not an S3 bucket. Which provider is the bucket from (AWS S3, Cloudflare R2, other)? We need bucket name, region or endpoint, access key and secret, set as Render environment variables. Until then step 4 uses the local folder.
2. **Branch name.** A local branch `student_management_dev` already exists. Use `student_management` as you said, or reuse that one?
3. **Old data.** The assistant never runs queries or changes on the shared database. The old `students` table is dropped by migration `V9` when you deploy; nothing uses it, so there is nothing to check first.

## 6. Standards for all steps (found by scanning the existing code, not written before)
**API base path.** Existing modules use `${api.prefix:/api/v1}/{slug}/<module>` (for example `/api/v1/{slug}/communication`). So the student API is `/api/v1/{slug}/students`, not `/api/v1/students` as design doc 01 section 4.2 says. The slug must match the logged-in school, otherwise 404.

**Who is calling.** The school and user come only from the verified tenant context (`CallerContext.require(slug, write)`), never from request data. Writes are refused while the school is suspended (read-only mode). Students and Communication both use `shared.context.CallerContext` and `shared.dto.PageResponse`.

**Security on every endpoint.** `@RequiresApplication("STUDENT_MANAGEMENT")` on the controller and `@PreAuthorize("@perm...")` on each method. Anyone holding any student permission may open the list and the profile header; each action needs its own permission.

**Errors.** Use the existing exceptions and `GlobalExceptionHandler`: `BadRequestException` 400, `ResourceNotFoundException` 404, `DuplicateResourceException` 409, validation errors 400. Added: a stale `version` gives 409 (`ObjectOptimisticLockingFailureException`).

**Structured logs (production style).** One line per business action in the existing key=value style: `operation=<name> outcome=<success|rejected|failed> organizationId=<id> userId=<id> studentId=<id> [reason=<code>]`. Rules: INFO for writes, WARN for rejected requests (duplicate, stale version, not allowed), ERROR only for unexpected failures (already done by the global handler), DEBUG for reads. **Never log personal data**: no names, dates of birth, mobiles, addresses, health or government IDs; ids and the Student ID code only. The request id is added automatically by the logging pattern.

**Step 2 decisions**
| Topic | Decision |
|---|---|
| Student ID | `STU-` plus the row id padded to 6 digits (`STU-000123`). The row id is platform-wide, so it is unique and never reused. Saved with a temporary code first, then set once from the id in the same transaction. |
| Status of a manually added student | ACTIVE. APPLICANT is for students created by Admission later. |
| Empty section rows | Personal, address, emergency contact, previous institution and health rows are created with the student (as designed). |
| Minimum fields on Add | First name, last name (unless single name), date of birth, gender, class or course, one responsible contact with relationship, name and mobile. Admission number is optional. |
| Mobile numbers | Spaces and hyphens removed before saving and before searching, so search and duplicate check compare the same format. |
| Search | One box `q`: name starts-with (case-insensitive), or exact Student ID, admission number or contact mobile. Plus filters status and class. Always one school, never pseudonymised students. Sorted by last name, first name, id. |
| Duplicate check | Same school, same date of birth, same first name (case-insensitive) and a matching contact mobile, including guardians. Up to 5 matches. Saving anyway needs `duplicateOverrideReason`; one `sd_duplicate_override` row per match. |
| Status changes | APPLICANT to ACTIVE or WITHDRAWN. ACTIVE to INACTIVE, TC_ISSUED, PASSED_OUT or WITHDRAWN. INACTIVE back to ACTIVE. TC_ISSUED, PASSED_OUT and WITHDRAWN are final. A reason is required for every exit status. Exit sets `exit_date` (starts the 3-year clock); going back to ACTIVE clears it. Making a student INACTIVE needs `student:delete`; other changes need `student:update`. Every change writes `sd_student_status_history`. |
| Classes and courses | Per tenant: list, add, rename, reorder, deactivate (never delete). School onboarding provisions Nursery, LKG, UKG and Class 1 to 12. V10 covers existing schools without classes. Colleges start empty. GET never provisions. Changes need `student:manage`. A deactivated class cannot be chosen for a new student. |
| Stale edits | The client sends the `version` it saw; a different current version gives 409. |

**Noted and deferred**
- Synthetic tests cover 50,000 prefix matches and page query counts. Production latency and index decisions require representative workload measurements.

