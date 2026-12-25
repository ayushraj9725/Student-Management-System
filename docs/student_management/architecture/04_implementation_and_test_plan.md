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
| Siblings | Students of one tenant sharing a parent (same mobile) are shown as siblings. |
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
- Add Student (minimum fields), Student ID generation, list and search (starts-with name, parent mobile, admission number, filters, paging max 100), profile header, status change with history, duplicate check and override.
- Standards settings (list, add, deactivate) and default standards by institution type.
- **Tests:** create, validation errors, duplicate admission number returns 409, duplicate check match and no-match, override saved with reason, status history rows, edit with old `version` returns 409, tenant isolation, permissions, search speed sanity with 50,000 generated rows on PostgreSQL.
- **You check:** add a few students from Postman or a simple page.

### Step 3: Profile sections
- Personal, Address, Parents (with primary rule, fee payer), Emergency contact, Pickup persons, Previous institution: read and save each section.
- Change history with mandatory reason for name, date of birth, gender.
- Completion % per section and overall, missing-items list, `ready_for_registration`.
- Siblings view (shared parent).
- **Tests:** each section saves and reloads; section absent without permission; only one primary parent; max two parents; change log rows with old and new values; reason required; completion numbers for known inputs; siblings found only inside the same tenant.
- **You check:** fill a full profile and watch the percent move.

### Step 4: Documents
- Document types settings, upload with type and size checks, verify and reject (reason), versions, expiry status.
- `FileStorage`: local folder now; S3 implementation once the bucket is confirmed.
- **Tests:** wrong type or oversize rejected; file content check (a renamed `.exe` is refused); new upload keeps old version; verify requires permission; download link only for allowed users and other tenants get 404; completion reacts to mandatory documents.
- **You check:** upload a real PDF and photo.

### Step 5: Health
- Health section, height and weight history, `medical_alert` flag.
- **Tests:** Health hidden for `student:read` holders; visible with health permissions; alert flag set and cleared; other modules' API returns the flag only.

### Step 6: Custom fields and lists
- Custom field settings (max 20, four types, retire not delete), values in section forms, dropdown lists with tenant additions.
- **Tests:** the 21st field is refused, including two requests at the same moment; type cannot change; retired field hidden but data kept; value type validation; follows its section's permission.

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
