# Student Directory: Architecture and Database Design (Version 1)

Based on `business_requirements/02_student_directory_requirements.md` (called "REQ" below).
Status: draft for review. No code is written yet.

## 1. Design decisions (read this first)
| # | Decision | Why |
|---|----------|-----|
| D1 | **Global fields are real database columns**, one table per section (personal, address, health...). Only **custom fields** use the generic "field + value" tables. | Global fields are fixed for every tenant (REQ rule 1). Plain columns are simple, typed, validated and fast. The generic tables stay small because custom fields are rare (max 20). *This replaces the earlier "everything in a field list" idea.* |
| D2 | Part of the existing Spring Boot app (modular monolith): new package `com.student.management.students`. No new service. | Same login, tenant, entitlement and database. Simplest to run on Render and AWS. |
| D3 | Every table has `organization_id`. The tenant always comes from the logged-in user's `TenantContext`, **never from the request**. | Strict tenant separation (REQ rule 8). |
| D4 | Sensitive columns are encrypted in the app (AES-256-GCM) before they reach the database. | REQ rule 4. A database leak alone does not expose Aadhaar, health, etc. |
| D5 | Documents live in **object storage** (S3 compatible), not in the database and not on the server disk. | Render disks are wiped on every deploy. |
| D6 | Other modules read the directory only through one Java interface (`StudentDirectoryApi`), never its tables. | REQ section 8: one writer, many readers. |
| D7 | Plain SQL types only (BIGINT, VARCHAR, TEXT, DATE, TIMESTAMP, BOOLEAN). No jsonb, no partial indexes, no Postgres-only features. | Tests run on H2, production on PostgreSQL. |

## 2. Where it fits
```
React app (/{slug}/students)
        |  HTTPS + JWT
Spring Boot app
  iam (login, roles)        applications (entitlement STUDENT_MANAGEMENT)
  students  <-- this design      communication, admission, academic, fee (read only)
        |                              |
   PostgreSQL (Neon)            Object storage (documents, photos)
```
Package layout (same style as `iam` and `platform`):
`students/controller`, `service`, `repository`, `entity`, `dto`, `mapper`, `security` (permission checks, masking), `crypto` (encryption), `storage` (file storage interface), `report` (preview and PDF), `job` (retention), `api` (read-only interface for other modules).

## 3. Database design
All tables are in the `public` schema, prefix `sd_`.

**How to read the tables**
- **Type** is the PostgreSQL type. `TEXT (S)` = the value is encrypted by the app before saving (stored as cipher text, so the column is TEXT and cannot be searched).
- **Null** = `NN` not null, `Y` can be empty.
- **Links to** = foreign key target. Index tables list the index type: `PRIMARY KEY`, `UNIQUE`, or `INDEX` (normal B-tree). PostgreSQL does not index foreign keys by itself, so every foreign key is covered by an index below.
- **Common columns** (not repeated in each table): `id BIGINT` primary key (generated), `organization_id BIGINT NN` linking to `organizations(id)` on every table except the global rows of `sd_lookup_value`.
- **Audit columns** `created_at`, `updated_at` (TIMESTAMP WITH TIME ZONE), `created_by`, `updated_by` (BIGINT) come from `BaseEntity` on every table **except the append-only tables** (`sd_student_status_history`, `sd_change_log`, `sd_access_log`, `sd_duplicate_override`), which have their own who and when columns and are never updated or deleted.
- **Section tables are created empty with the student**, and staged completion is allowed, so their data columns are nullable in the database. "Mandatory" rules from the REQ are checked by the service and drive the completion percent.

### 3.1 Core

#### `sd_student`: the searchable student row
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_code | VARCHAR(20) | NN | The Student ID (for example `STU-000123`). Generated, permanent, never reused. |
| admission_number | VARCHAR(50) | Y | Given by the school. |
| status | VARCHAR(20) | NN | APPLICANT, ACTIVE, INACTIVE, TC_ISSUED, PASSED_OUT, WITHDRAWN. Default APPLICANT. |
| standard_id | BIGINT | NN | `sd_standard(id)` |
| first_name | VARCHAR(100) | NN | |
| middle_name | VARCHAR(100) | Y | |
| last_name | VARCHAR(100) | Y | Empty only when `single_name` is true. |
| single_name | BOOLEAN | NN | Default false. |
| full_name | VARCHAR(300) | NN | Built from the three names. |
| date_of_birth | DATE | NN | Check: not in the future. |
| gender | VARCHAR(20) | NN | MALE, FEMALE, OTHER, PREFER_NOT_TO_SAY |
| completion_percent | INT | NN | 0 to 100. Default 0. |
| ready_for_registration | BOOLEAN | NN | Default false. |
| medical_alert | BOOLEAN | NN | Default false. Set from Health. |
| exit_date | DATE | Y | Set when status becomes an exit status. Starts the 3-year clock. |
| pseudonymised_at | TIMESTAMP WITH TIME ZONE | Y | Set by the retention job. |
| version | BIGINT | NN | Optimistic locking. Default 0. |

| Index name | Type | Columns | Used for |
|---|---|---|---|
| pk_sd_student | PRIMARY KEY | id | |
| uq_sd_student_code | UNIQUE | student_code | Student ID lookup |
| uq_sd_student_admission | UNIQUE | organization_id, admission_number | No duplicate admission number in a tenant (many NULLs allowed) |
| ix_sd_student_org_status | INDEX | organization_id, status | List filter by status |
| ix_sd_student_org_standard | INDEX | organization_id, standard_id | List filter by standard; also covers the foreign key |
| ix_sd_student_org_name | INDEX | organization_id, last_name, first_name | Starts-with name search |
| ix_sd_student_org_dob | INDEX | organization_id, date_of_birth | Duplicate check |
| ix_sd_student_exit | INDEX | exit_date | Retention job |

#### `sd_student_status_history`: every status change
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| from_status | VARCHAR(20) | Y | Empty for the first status. |
| to_status | VARCHAR(20) | NN | |
| reason | VARCHAR(500) | Y | |
| changed_by | BIGINT | NN | `users(id)` |
| changed_at | TIMESTAMP WITH TIME ZONE | NN | |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_student_status_history | PRIMARY KEY | id |
| ix_sd_status_hist_student | INDEX | student_id, changed_at |

#### `sd_standard`: the tenant's list of classes or courses
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| name | VARCHAR(100) | NN | "Class 5", "B.Com Sem 1" |
| sort_order | INT | NN | Default 0. |
| active | BOOLEAN | NN | Default true. A used standard is deactivated, not deleted. |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_standard | PRIMARY KEY | id |
| uq_sd_standard_name | UNIQUE | organization_id, name |

### 3.2 Sections (one row per student unless noted)

#### `sd_personal`: one row per student (REQ 6.2)
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| name_as_per_govt_id | VARCHAR(300) | Y | India |
| nickname | VARCHAR(100) | Y | |
| name_local_script | VARCHAR(300) | Y | |
| dob_in_words | VARCHAR(300) | Y | System generated. India |
| nationality_code | VARCHAR(40) | Y | Value of list NATIONALITY in `sd_lookup_value` |
| mother_tongue_code | VARCHAR(40) | Y | List MOTHER_TONGUE |
| place_of_birth | VARCHAR(200) | Y | |
| religion | TEXT (S) | Y | |
| social_category | TEXT (S) | Y | India |
| minority_status | TEXT (S) | Y | India. Stored as Y or N. |
| blood_group | TEXT (S) | Y | |
| identification_marks | VARCHAR(500) | Y | India |
| special_needs | TEXT (S) | Y | Stored as Y or N. |
| special_needs_type | TEXT (S) | Y | |
| birth_certificate_number | VARCHAR(50) | Y | |
| government_id | TEXT (S) | Y | Aadhaar or national ID |
| pen | TEXT (S) | Y | India |
| apaar | TEXT (S) | Y | India |
| student_mobile | VARCHAR(20) | Y | |
| student_email | VARCHAR(150) | Y | |
| photo_document_id | BIGINT | Y | `sd_student_document(id)` (the Photograph document) |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_personal | PRIMARY KEY | id |
| uq_sd_personal_student | UNIQUE | student_id |
| ix_sd_personal_photo | INDEX | photo_document_id |

#### `sd_address`: one row per student (REQ 6.3)
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| current_line1 | VARCHAR(200) | Y | |
| current_line2 | VARCHAR(200) | Y | |
| current_city | VARCHAR(100) | Y | |
| current_district | VARCHAR(100) | Y | India |
| current_state | VARCHAR(100) | Y | |
| current_pin_code | VARCHAR(12) | Y | |
| current_country | VARCHAR(100) | Y | |
| permanent_same_as_current | BOOLEAN | NN | Default true. |
| permanent_line1 | VARCHAR(200) | Y | Used only when the flag is false. |
| permanent_line2 | VARCHAR(200) | Y | |
| permanent_city | VARCHAR(100) | Y | |
| permanent_district | VARCHAR(100) | Y | |
| permanent_state | VARCHAR(100) | Y | |
| permanent_pin_code | VARCHAR(12) | Y | |
| permanent_country | VARCHAR(100) | Y | |
| residence_type | VARCHAR(20) | Y | OWN, RENTED, HOSTEL, OTHER |
| urban_rural | VARCHAR(10) | Y | URBAN or RURAL. India |
| map_latitude | NUMERIC(9,6) | Y | |
| map_longitude | NUMERIC(9,6) | Y | |
| alternate_contact_number | VARCHAR(20) | Y | |
| family_email | VARCHAR(150) | Y | |

The primary contact mobile is not stored here; it is read from the primary contact in `sd_parent`.

| Index name | Type | Columns |
|---|---|---|
| pk_sd_address | PRIMARY KEY | id |
| uq_sd_address_student | UNIQUE | student_id |

#### `sd_parent`: one contact per relationship per student (REQ 6.4)
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| relationship | VARCHAR(20) | NN | FATHER, MOTHER, BROTHER, SISTER, GRANDFATHER, GRANDMOTHER, UNCLE, AUNT, LEGAL_GUARDIAN or OTHER (V11) |
| full_name | VARCHAR(200) | Y | |
| mobile | VARCHAR(20) | Y | |
| email | VARCHAR(150) | Y | |
| is_primary | BOOLEAN | NN | Default false. Exactly one primary per student, checked by the service. |
| is_fee_payer | BOOLEAN | NN | Default false. |
| qualification | VARCHAR(100) | Y | |
| occupation | VARCHAR(100) | Y | |
| organisation_designation | VARCHAR(200) | Y | |
| annual_income | TEXT (S) | Y | |
| government_id | TEXT (S) | Y | |
| address_text | VARCHAR(500) | Y | Only if different from the student's. |
| photo_storage_key | VARCHAR(400) | Y | File in object storage, for pick-up check. |
| can_pickup | BOOLEAN | NN | Default false. |
| custody_note | TEXT (S) | Y | |
| preferred_language | VARCHAR(30) | Y | |
| preferred_channel | VARCHAR(20) | Y | SMS, APP, EMAIL, WHATSAPP |

| Index name | Type | Columns | Used for |
|---|---|---|---|
| pk_sd_parent | PRIMARY KEY | id | |
| uq_sd_parent_student_rel | UNIQUE | student_id, relationship | One contact per relationship; also covers the foreign key |
| ix_sd_parent_org_mobile | INDEX | organization_id, mobile | Parent search, duplicate check, siblings |

#### `sd_emergency_contact`: one row per student
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| name | VARCHAR(200) | Y | |
| relation | VARCHAR(50) | Y | |
| phone | VARCHAR(20) | Y | |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_emergency_contact | PRIMARY KEY | id |
| uq_sd_emergency_student | UNIQUE | student_id |

#### `sd_pickup_person`: extra authorised pick-up persons, many per student
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| name | VARCHAR(200) | NN | |
| relation | VARCHAR(50) | Y | |
| phone | VARCHAR(20) | Y | |
| photo_storage_key | VARCHAR(400) | Y | |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_pickup_person | PRIMARY KEY | id |
| ix_sd_pickup_student | INDEX | student_id |

#### `sd_previous_institution`: one row per student (REQ 6.5)
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| first_time_admission | BOOLEAN | Y | Empty until answered (mandatory question). |
| institution_name | VARCHAR(200) | Y | |
| board_or_university | VARCHAR(100) | Y | |
| last_class_completed | VARCHAR(100) | Y | |
| last_year_attended | VARCHAR(20) | Y | |
| tc_number | VARCHAR(50) | Y | India |
| tc_date | DATE | Y | India |
| address_city | VARCHAR(300) | Y | |
| medium_of_instruction | VARCHAR(50) | Y | |
| last_result | VARCHAR(100) | Y | |
| reason_for_leaving | VARCHAR(500) | Y | |
| languages_studied | VARCHAR(300) | Y | |
| registration_number | VARCHAR(100) | Y | Previous institution's affiliation number. |
| entrance_score | NUMERIC(6,2) | Y | Written by Admission. |
| achievements | TEXT | Y | |
| co_curricular_interests | VARCHAR(500) | Y | |
| learning_support_note | TEXT (S) | Y | |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_previous_institution | PRIMARY KEY | id |
| uq_sd_previous_student | UNIQUE | student_id |

#### `sd_health`: one row per student (REQ 6.7)
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| emergency_treatment_consent | BOOLEAN | Y | Optional; only true permits recording medical details. |
| hospital_doctor_name | TEXT (S) | Y | |
| hospital_doctor_phone | TEXT (S) | Y | |
| allergies | TEXT (S) | Y | Drives `medical_alert`. |
| chronic_conditions | TEXT (S) | Y | Drives `medical_alert`. |
| medication | TEXT (S) | Y | |
| vaccination_note | TEXT (S) | Y | The vaccination file is a Document type. |
| vision_hearing_speech | TEXT (S) | Y | |
| disability_type | TEXT (S) | Y | |
| disability_percent | TEXT (S) | Y | |
| disability_certificate_details | TEXT (S) | Y | |
| support_plan | TEXT (S) | Y | The plan file is a Document type. |
| dietary_restrictions | TEXT (S) | Y | |
| insurance_provider | TEXT (S) | Y | |
| insurance_policy_number | TEXT (S) | Y | |
| counselling_note | TEXT (S) | Y | Counsellor or medical role only. |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_health | PRIMARY KEY | id |
| uq_sd_health_student | UNIQUE | student_id |

#### `sd_health_measurement`: height and weight history, many per student
Numbers stay plain so they can be charted; access is still controlled by the Health section permission.
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| measured_on | DATE | NN | |
| height_cm | NUMERIC(5,1) | Y | |
| weight_kg | NUMERIC(5,1) | Y | |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_health_measurement | PRIMARY KEY | id |
| ix_sd_measure_student | INDEX | student_id, measured_on |

### 3.3 Documents

#### `sd_document_type`: the tenant's document list
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| name | VARCHAR(100) | NN | "Birth certificate" |
| requirement | VARCHAR(1) | NN | M, C or O |
| condition_note | VARCHAR(300) | Y | For C, for example "Required if not first-time admission". |
| sensitive | BOOLEAN | NN | Default false. Sensitive types follow the reveal permission. |
| active | BOOLEAN | NN | Default true. |
| sort_order | INT | NN | Default 0. |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_document_type | PRIMARY KEY | id |
| uq_sd_doctype_name | UNIQUE | organization_id, name |

#### `sd_student_document`: one row per student per document type
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| document_type_id | BIGINT | NN | `sd_document_type(id)` |
| document_number | VARCHAR(100) | Y | |
| issue_date | DATE | Y | |
| expiry_date | DATE | Y | |
| status | VARCHAR(10) | NN | PENDING, UPLOADED, VERIFIED, REJECTED, EXPIRED. Default PENDING. |
| rejection_reason | VARCHAR(500) | Y | Required when REJECTED. |
| verified_by | BIGINT | Y | `users(id)`. Required when VERIFIED. |
| verified_on | TIMESTAMP WITH TIME ZONE | Y | |

| Index name | Type | Columns | Used for |
|---|---|---|---|
| pk_sd_student_document | PRIMARY KEY | id | |
| uq_sd_studoc_student_type | UNIQUE | student_id, document_type_id | One record per type; covers the student foreign key |
| ix_sd_studoc_type | INDEX | document_type_id | Foreign key |
| ix_sd_studoc_org_status | INDEX | organization_id, status | Missing documents report |

#### `sd_document_file`: file versions of a document
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_document_id | BIGINT | NN | `sd_student_document(id)` |
| storage_key | VARCHAR(400) | NN | Path in object storage. |
| file_name | VARCHAR(255) | NN | |
| content_type | VARCHAR(100) | NN | application/pdf, image/jpeg, image/png |
| size_bytes | BIGINT | NN | |
| checksum | VARCHAR(64) | NN | SHA-256 |
| is_current | BOOLEAN | NN | One current file per document, older ones kept. |
| uploaded_by | BIGINT | NN | `users(id)` |
| uploaded_at | TIMESTAMP WITH TIME ZONE | NN | |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_document_file | PRIMARY KEY | id |
| uq_sd_docfile_key | UNIQUE | storage_key |
| ix_sd_docfile_document | INDEX | student_document_id, is_current |

### 3.4 Dropdown lists

#### `sd_lookup_value`: dropdown values, global and tenant-added
`organization_id` is empty for global values (everyone sees them) and set for a value the tenant added. This is the only table where `organization_id` can be empty. It links to `organizations(id)`.
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| organization_id | BIGINT | Y | `organizations(id)` |
| list_code | VARCHAR(40) | NN | NATIONALITY, MOTHER_TONGUE, BOARD, MEDIUM, QUALIFICATION... |
| code | VARCHAR(40) | NN | |
| label | VARCHAR(150) | NN | |
| sort_order | INT | NN | Default 0. |
| active | BOOLEAN | NN | Default true. |
| version | BIGINT | NN | Current revision of this choice. |

| Index name | Type | Columns | Notes |
|---|---|---|---|
| pk_sd_lookup_value | PRIMARY KEY | id | |
| uq_sd_lookup | UNIQUE | organization_id, list_code, code | Does not stop two global rows with the same code (NULL); the seed code prevents that. |
| ix_sd_lookup_list | INDEX | list_code, organization_id | Loading one dropdown |

### 3.5 Custom fields (the only generic part)

A custom field is defined **once per tenant** and is the same for **all students** of that tenant. Each student only has its own value (`sd_custom_field_value`). There is no "only for some classes" option in version 1.

#### `sd_custom_field`: field definitions, max 20 active per tenant
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| code | VARCHAR(50) | NN | Machine name, never changes. |
| label | VARCHAR(100) | NN | |
| section | VARCHAR(30) | NN | PERSONAL, ADDRESS, PARENTS, PREVIOUS_INSTITUTION, DOCUMENTS, HEALTH, CUSTOM |
| data_type | VARCHAR(10) | NN | TEXT, NUMBER, DATE, DROPDOWN. Cannot change after creation. |
| required | BOOLEAN | NN | Default false. |
| help_text | VARCHAR(300) | Y | |
| default_value | VARCHAR(200) | Y | |
| options | TEXT | Y | Dropdown choices, one per line. |
| sensitive | BOOLEAN | NN | Mask answers and history. Always true for Health. Storage encryption is deferred. |
| retired | BOOLEAN | NN | Default false. Retired = hidden, old values kept. |
| active_slot | INT | Y | 1–20 when active, null when retired. |
| version | BIGINT | NN | Current revision of the definition. |
| sort_order | INT | NN | Default 0. |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_custom_field | PRIMARY KEY | id |
| uq_sd_cfield_code | UNIQUE | organization_id, code |
| uq_sd_custom_field_slot | UNIQUE | organization_id, active_slot |

#### `sd_custom_field_value`: the values
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| custom_field_id | BIGINT | NN | `sd_custom_field(id)` |
| field_value | TEXT | Y | Type-checked text. An explicit clear stores null. The converter currently passes values through unchanged. |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_custom_field_value | PRIMARY KEY | id |
| uq_sd_cvalue_student_field | UNIQUE | student_id, custom_field_id |
| ix_sd_cvalue_field | INDEX | custom_field_id |

### 3.6 Completion and history

#### `sd_completion`: percent and missing items per section
One row per student per section, plus one row with section `OVERALL`.
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| student_id | BIGINT | NN | `sd_student(id)` |
| section | VARCHAR(30) | NN | |
| percent | INT | NN | 0 to 100 |
| missing_items | TEXT | Y | One readable line per missing item. |

| Index name | Type | Columns | Used for |
|---|---|---|---|
| pk_sd_completion | PRIMARY KEY | id | |
| uq_sd_completion_student_section | UNIQUE | student_id, section | Covers the student foreign key |
| ix_sd_completion_report | INDEX | organization_id, section, percent | Completion report |

#### `sd_change_log`: append-only field history
No audit columns; the rows are never updated or deleted.
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| organization_id | BIGINT | NN | `organizations(id)` |
| student_id | BIGINT | NN | `sd_student(id)` |
| section | VARCHAR(30) | NN | |
| field_code | VARCHAR(80) | NN | For example `personal.date_of_birth` or `custom.bus_route`. |
| old_value | TEXT | Y | Encrypted when the field is sensitive. |
| new_value | TEXT | Y | Encrypted when the field is sensitive. |
| reason | VARCHAR(500) | Y | Required for name, date of birth, gender. |
| changed_by | BIGINT | NN | `users(id)` |
| changed_at | TIMESTAMP WITH TIME ZONE | NN | |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_change_log | PRIMARY KEY | id |
| ix_sd_changelog_student | INDEX | student_id, changed_at |
| ix_sd_changelog_user | INDEX | changed_by |

#### `sd_access_log`: append-only log of reveal, preview and download
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| organization_id | BIGINT | NN | `organizations(id)` |
| user_id | BIGINT | NN | `users(id)` |
| student_id | BIGINT | NN | `sd_student(id)` |
| action | VARCHAR(20) | NN | REVEAL, PREVIEW, DOWNLOAD, EMERGENCY_CARD, DOCUMENT_DOWNLOAD |
| section | VARCHAR(30) | Y | |
| field_code | VARCHAR(80) | Y | Set for REVEAL. |
| ip_address | VARCHAR(45) | Y | |
| accessed_at | TIMESTAMP WITH TIME ZONE | NN | |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_access_log | PRIMARY KEY | id |
| ix_sd_accesslog_org_time | INDEX | organization_id, accessed_at |
| ix_sd_accesslog_student | INDEX | student_id, accessed_at |
| ix_sd_accesslog_user | INDEX | user_id, accessed_at |

#### `sd_duplicate_override`: saved despite a duplicate warning
| Column | Type | Null | Links to / Notes |
|---|---|---|---|
| organization_id | BIGINT | NN | `organizations(id)` |
| student_id | BIGINT | NN | `sd_student(id)` (the new student) |
| matched_student_id | BIGINT | NN | `sd_student(id)` (the student it looked like) |
| reason | VARCHAR(500) | NN | |
| overridden_by | BIGINT | NN | `users(id)` |
| overridden_at | TIMESTAMP WITH TIME ZONE | NN | |

| Index name | Type | Columns |
|---|---|---|
| pk_sd_duplicate_override | PRIMARY KEY | id |
| ix_sd_dupover_student | INDEX | student_id |
| ix_sd_dupover_matched | INDEX | matched_student_id |

### 3.7 Relationships
```mermaid
erDiagram
    ORGANIZATION ||--o{ SD_STUDENT : has
    SD_STANDARD ||--o{ SD_STUDENT : "admitted to"
    SD_STUDENT ||--|| SD_PERSONAL : has
    SD_STUDENT ||--|| SD_ADDRESS : has
    SD_STUDENT ||--|{ SD_PARENT : "one per relationship"
    SD_STUDENT ||--|| SD_EMERGENCY_CONTACT : has
    SD_STUDENT ||--o{ SD_PICKUP_PERSON : has
    SD_STUDENT ||--|| SD_PREVIOUS_INSTITUTION : has
    SD_STUDENT ||--|| SD_HEALTH : has
    SD_STUDENT ||--o{ SD_HEALTH_MEASUREMENT : has
    SD_STUDENT ||--o{ SD_STUDENT_DOCUMENT : has
    SD_DOCUMENT_TYPE ||--o{ SD_STUDENT_DOCUMENT : "type of"
    SD_STUDENT_DOCUMENT ||--o{ SD_DOCUMENT_FILE : versions
    SD_STUDENT ||--o{ SD_CUSTOM_FIELD_VALUE : has
    SD_CUSTOM_FIELD ||--o{ SD_CUSTOM_FIELD_VALUE : "value of"
    SD_STUDENT ||--o{ SD_COMPLETION : "per section"
    SD_STUDENT ||--o{ SD_CHANGE_LOG : history
```
Section rows (`sd_personal`, `sd_address`, `sd_health`...) are created together with the student (empty), so a screen never has to handle "row missing".
**Possible siblings** have no table: within one tenant, match a father or mother mobile on both profiles. Shared guardian numbers alone do not qualify.

### 3.8 Constraints (indexes are listed under each table)
- Every child table carries `organization_id`, so a tenant query never needs a join to be safe.
- Foreign keys on all links. No cascade delete (no hard delete in this module).
- Check constraints: `relationship` from the V11 list; status, level, data type and requirement values from fixed lists; `date_of_birth` not in the future; `percent` between 0 and 100.
- The service checks for one primary contact and one current file per document inside a transaction. Custom fields use a unique slot per school and a range check so even concurrent requests cannot exceed 20 active fields.

## 4. Backend design

### 4.1 Rules every request follows
1. Controller checks the **application is enabled** (`@RequiresApplication("STUDENT_MANAGEMENT")`, already in the repo) and the **permission** with `@PreAuthorize`. Existing permissions used: `student:read`, `student:create`, `student:update`, `student:delete`, `student:export`, `student:manage`. New ones added to `PermissionCatalog`: `student:reveal` and a read and update pair for each section (`student:personal:read`, `student:personal:update`, same for `address`, `parents`, `previous`, `documents`, `health`). Meaning of each is in REQ section 4. Roles and who gets which permission are managed in the existing IAM role builder, so there is no student-specific access table.
2. **Section check in one place:** a small `SectionPermissionPolicy` answers "can this user read or update section X?": yes if they hold `student:<section>:read` or `:update`, or (for every section except Health) `student:read` or `student:update`. The service asks it before reading or saving a section. A section the user may not read is absent from the response, so the screen shows only allowed tabs. The profile header needs any student permission. Sensitive values stay masked without `student:reveal`.
3. Repository methods always take `organizationId` (for example `findByIdAndOrganizationId`). Plain `findById` and unscoped `findAll` are not allowed (guardrail). A test scans the repositories to enforce this.
4. Lists use `Pageable`, page size capped at 100.
5. Edits send the `version`; a mismatch returns **409 Conflict**. Duplicate admission number also returns 409.

### 4.2 API (all under `/api/v1/{slug}/students`, see plan doc 04 section 6)
The table below includes planned features. See the [Student Management API reference](api_design/README.md) for implemented routes, request and response examples, access rules and tests.

| Purpose | Call |
|---|---|
| List and search | `GET /` (q, status, standardId, completion, page, size) |
| Duplicate check | `POST /duplicate-check` (first name, date of birth, contact mobile in `parentMobile`) |
| Add (minimum fields) | `POST /` (with optional `duplicateOverrideReason`) |
| Profile header | `GET /{id}` |
| Read and save a section | `GET /{id}/sections/{section}`, `PUT /{id}/sections/{section}` (section = personal, address, parents, previous-institution, health, custom) |
| [Health measurements](api_design/student_health.md) | Append with `PUT /{id}/sections/health`. Read dated entries with `GET /{id}/sections/health/measurements` (page, size). |
| Reveal a sensitive value | `POST /{id}/reveal` (field code) |
| Documents | `GET /{id}/documents`, `POST /{id}/documents/{typeId}/files` (upload), `PUT /{id}/documents/{docId}/status` (verify or reject), `GET /{id}/documents/{docId}/files/{fileId}` (short-lived download link) |
| Status | `POST /{id}/status` (reason) |
| Completion | `GET /{id}/completion`, `GET /completion-report` |
| History | `GET /{id}/history` |
| Possible siblings | `GET /{id}/siblings` (requires access to parents and guardians) |
| Preview and download | `GET /{id}/preview?sections=`, `GET /{id}/download?sections=`, `GET /{id}/emergency-card` |
| Settings | `/settings/custom-fields`, `/settings/standards`, `/settings/document-types`, `/settings/lookups` (permission `student:manage`) |
Errors use the existing error format of the app. Validation messages are clear and per field.

### 4.3 Encryption and masking
The [profile API](api_design/student_profiles.md#reveal-one-sensitive-value) masks sensitive values and audits individual reveals. The encryption and key management below are planned; the current storage converter does not encrypt data.

- A JPA converter encrypts `S` columns with AES-256-GCM. Stored value = key id + random IV + cipher text, so keys can be rotated later.
- The key comes from an environment secret (`STUDENT_DATA_KEY`), never from code or the database. Lost key = unreadable data, so it must be backed up with the other secrets.
- Responses carry **masked** values (for example `XXXX-XXXX-1234`) unless the user has `student:reveal` **and** calls reveal; each reveal writes `sd_access_log`.
- Encrypted columns cannot be searched. None of them is a search field (names, mobile, admission number are not encrypted).
- Application logs never print sensitive values.

### 4.4 Duplicate check
Match = same tenant, same date of birth, same first name (case-insensitive) and a matching contact mobile, including guardians. Returns up to 5 matches with name, DOB, Student ID and standard. Saving anyway needs a reason (stored in `sd_duplicate_override`). Admission number duplicates are blocked by the unique constraint.

### 4.5 Completion and "ready for registration"
After each section save, the service recalculates `sd_completion` and the [weighted average](api_design/student_profiles.md) of the five non-Health sections. Health keeps its own progress but never blocks `ready_for_registration`. All mandatory fields and verified, unexpired required documents still count. Admission reads the result and missing items through `StudentDirectoryApi`.

### 4.6 Change history
A single service method applies every section update: it compares old and new values field by field, writes one `sd_change_log` row per changed field, and saves, in one transaction. Name, date of birth and gender edits are rejected without a `reason`.

### 4.7 Documents
- The [document API](api_design/student_documents.md) uses `FileStorage`. The [current implementation](../technical_discussions/document_management/README.md) uses a local folder for development and tests. A [private S3 or R2 bucket](../technical_discussions/document_management/production_storage.md) is planned for production.
- Key pattern: `org/{organizationId}/student/{studentId}/{documentId}/{random UUID}`. The final part is not the numeric file ID.
- Upload goes through our API: maximum 2 MB (2,097,152 bytes) per file. Student photos accept JPG/JPEG and PNG only. Other types also accept PDF. The server validates content and extension. Virus scanning is a separate open point.
- Download = permission check, then a link valid for 5 minutes. The bucket is never public.

### 4.8 Preview and PDF
Server builds one HTML page from the profile (only sections the user may see, sensitive values masked unless allowed). **Preview** shows that HTML in the app; **Download** turns the same HTML into PDF, so both always match. Nothing is stored: generated on demand, logged in `sd_access_log`. Large requests are limited per user (a few downloads per minute).

### 4.9 Retention job (3 years after exit)
The [retention job](../../../backend/src/main/java/com/student/management/students/job/StudentRetentionJob.java) runs daily at 03:00 server time (`students.retention.cron`; disabled on H2). It covers all schools, even after suspension or application removal. Only Inactive, TC Issued, Passed Out and Withdrawn students with an exit date strictly older than three calendar years and no `pseudonymised_at` qualify. Reactivation clears the exit date.

Each transaction locks up to 50 students, clears identifying values across sections, document versions and history, and sets `pseudonymised_at`. Record numbers, event records and non-identifying counts remain. No user can open or list these profiles. After commit, the job removes every stored version. Nonzero file sizes mark pending cleanup and still count toward usage. Missing storage or failed removal leaves the file pending for the next run. The summary logs counts only. See [retention tests](../../../backend/src/test/java/com/student/management/students/api/StudentRetentionTest.java) and [file retry tests](../../../backend/src/test/java/com/student/management/students/api/StudentDocumentApiTest.java).

### 4.10 What other modules get
`StudentDirectoryApi` (read only, tenant scoped): get by Student ID, list by ids, search by tenant and standard, primary contact, emergency contact, siblings, medical alert flag, completion state. It returns small read objects, never entities, and never health details or sensitive values.

## 5. Frontend design
Routes under `/{slug}/students`: list, add, `:id` (profile with tabs), `completion`, `settings` (custom fields, lists).
- Menu and buttons appear only if the user has the permission (the API response tells which sections and actions are allowed).
- Section tabs save independently; partial save and resume are the default (autosave is not in version 1).
- Mobile-friendly: single column forms on small screens, list becomes cards.
- Custom fields are drawn from their definition (text, number, date, dropdown). Global fields are fixed forms.

## 6. Functional requirement to design map
| REQ item | Where it is met |
|---|---|
| Sections and global fields | 3.2 tables, 4.2 section API |
| Custom fields (max 20, 4 types, retire not delete) | 3.5, limit check in same transaction |
| Roles and permissions, reveal permission | 4.1, 4.3 (existing IAM roles and permissions) |
| Duplicate check | 4.4 |
| Completion and missing items | 3.6 `sd_completion`, 4.5 |
| Change history, reason for identity fields | 4.6 |
| Audit of reveal, preview, download | `sd_access_log` |
| Documents with versions and status | 3.3, 4.7 |
| Preview and download, emergency card | 4.8 |
| Siblings | 3.7 (same parent mobile) |
| Retention 3 years, pseudonymise | 4.9 |
| Other modules read only | 4.10 |

## 7. Non-functional requirements
| Area | Target | How |
|---|---|---|
| Search speed | under 2 s for 50,000 students per tenant | Indexes in 3.8. Name search is **starts-with** on last and first name. Contact mobile and admission number are exact. Contains-search is not in version 1. |
| Profile load | under 2 s | Header loads first; each tab loads its own section on open. Documents list does not load files. |
| Security | Tenant isolation, encryption, masking, audit | D3, D4, 4.1, 4.3, access log. |
| Privacy | Consent tick, 3-year retention, no hard delete | REQ rules 4 and 5, 4.9. |
| Data integrity | No lost edits, no duplicates | Optimistic locking, unique constraints, one transaction per section save. |
| Availability | Same as the platform (Render and Neon) | No extra moving parts except object storage. Retention job and PDF are safe to retry. |
| Scalability | Many tenants, 50,000 students each | Every table indexed by `organization_id`. Estimate: 1,000 tenants x 1,000 students is about 1 million students and about 10 million child rows, normal for PostgreSQL. |
| Backup | Database and documents | Neon backups for data; storage versioning for documents; the encryption key is stored separately but backed up. |
| Maintainability | Same code style, tests | Same layering as `iam`. Tests: tenant isolation, permission checks (Health, reveal), encryption round trip, duplicate check, custom field limit, retention job. |
| Usability | Mobile-friendly, clear messages | Section 5. |
| Observability | Find problems fast | Existing request id in logs; job summary lines; no sensitive data in logs. |

## 8. Database migration plan
- One new Flyway migration (`V7__student_directory.sql`) creates all `sd_` tables. Every statement uses `IF NOT EXISTS` (the dev and Render databases are shared, see the earlier drift issue). All audit columns are BIGINT.
- The old `students` table (college style, not used by any code) is dropped in the same migration, **only if it is empty**. Needs your approval (section 10).
- School classes are provisioned at onboarding. V10 fills empty school catalogs only. Colleges add courses themselves. Reading settings does not write defaults.
- JPA `ddl-auto=validate` is used in prod, so every entity must match the migration exactly (checked by running the backend test suite).

## 9. Build order
1. Foundation: migration, tenant base entity, encryption converter, new permissions, `StudentDirectoryApi` skeleton.
2. Student core: add (minimum), list and search, profile header, status, duplicate check.
3. Sections: personal, address, parents (with emergency contact and pickup persons), previous institution, with completion and change history.
4. Documents: types, upload, verify, versions.
5. Health section, medical alert.
6. Custom fields and settings pages (custom fields, lists, standards).
7. Preview, PDF and emergency card.
8. Completion report, retention job, hardening (rate limits, tests).
Each step is releasable on its own.

## 10. Points for your decision
1. **Institution type.** The organization table has no "school or college" type. The REQ needs it for labels ("Previous school" or "Previous college") and default standards. Proposal: add `institution_type` to the organization (small change in the platform module).
2. **Old `students` table.** Drop it in V7 if empty? (I will check the shared database first.)
3. **Object storage provider** for Render dev and AWS prod (for example AWS S3 for both, or Cloudflare R2 for dev). A bucket and keys are needed before step 4.
4. **Virus scan** on uploads: version 1 checks type and size only, scanning added later? REQ says "scanned for malware".
5. **Staff multi-factor login** for people who can reveal sensitive data (REQ non-functional). It belongs to the login system, not this module. Version 1 ships without it?
6. **PDF library.** Proposal: HTML template to PDF with an open-source library (OpenHTMLtoPDF). Needs to render Indian scripts, so a Unicode font is bundled.
7. **Possible siblings:** a changed parent number may remove a suggestion. No permanent family link is inferred.

