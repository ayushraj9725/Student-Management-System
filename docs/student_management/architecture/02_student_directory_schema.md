# Student Directory: Connected Table Design

Companion to `01_student_directory_design.md` (which has the full detail, rules and indexes of every table).
This page shows **all tables with their fields and how they connect**. 21 tables, prefix `sd_`.

How to read the diagrams
- `PK` primary key, `FK` foreign key (the comment says where it points), `UK` unique.
- `S` in the comment = value is encrypted by the app (stored as TEXT).
- Every table also has `organization_id` (FK to `organizations.id`) and, except the four append-only tables, the audit columns `created_at`, `updated_at`, `created_by`, `updated_by`. They are left out of the diagrams to keep them readable.
- Tables outside this module: `organizations`, `users`, `roles` (existing).
- `||--||` exactly one, `||--o{` one to many, `|o--o{` optional one to many.

## 1. Student and personal sections
```mermaid
erDiagram
    sd_standard ||--o{ sd_student : "admitted to"
    sd_student ||--o{ sd_student_status_history : "status changes"
    sd_student ||--|| sd_personal : has
    sd_student ||--|| sd_address : has
    sd_student ||--|| sd_emergency_contact : has
    sd_student ||--o{ sd_pickup_person : has

    sd_standard {
        bigint id PK
        varchar name UK "with organization_id"
        int sort_order
        boolean active
    }
    sd_student {
        bigint id PK
        varchar student_code UK "Student ID"
        varchar admission_number UK "with organization_id, may be empty"
        varchar status
        bigint standard_id FK "sd_standard.id"
        varchar first_name
        varchar middle_name
        varchar last_name
        boolean single_name
        varchar full_name
        date date_of_birth
        varchar gender
        int completion_percent
        boolean ready_for_registration
        boolean medical_alert
        date exit_date
        timestamptz pseudonymised_at
        bigint version
    }
    sd_student_status_history {
        bigint id PK
        bigint student_id FK "sd_student.id"
        varchar from_status
        varchar to_status
        varchar reason
        bigint changed_by FK "users.id"
        timestamptz changed_at
    }
    sd_personal {
        bigint id PK
        bigint student_id FK "sd_student.id, unique"
        varchar name_as_per_govt_id
        varchar nickname
        varchar name_local_script
        varchar dob_in_words
        varchar nationality_code "list NATIONALITY"
        varchar mother_tongue_code "list MOTHER_TONGUE"
        varchar place_of_birth
        text religion "S"
        text social_category "S"
        text minority_status "S"
        text blood_group "S"
        varchar identification_marks
        text special_needs "S"
        text special_needs_type "S"
        varchar birth_certificate_number
        text government_id "S"
        text pen "S"
        text apaar "S"
        varchar student_mobile
        varchar student_email
        bigint photo_document_id FK "sd_student_document.id"
    }
    sd_address {
        bigint id PK
        bigint student_id FK "sd_student.id, unique"
        varchar current_line1
        varchar current_line2
        varchar current_city
        varchar current_district
        varchar current_state
        varchar current_pin_code
        varchar current_country
        boolean permanent_same_as_current
        varchar permanent_line1
        varchar permanent_line2
        varchar permanent_city
        varchar permanent_district
        varchar permanent_state
        varchar permanent_pin_code
        varchar permanent_country
        varchar residence_type
        varchar urban_rural
        numeric map_latitude
        numeric map_longitude
        varchar alternate_contact_number
        varchar family_email
    }
    sd_emergency_contact {
        bigint id PK
        bigint student_id FK "sd_student.id, unique"
        varchar name
        varchar relation
        varchar phone
    }
    sd_pickup_person {
        bigint id PK
        bigint student_id FK "sd_student.id"
        varchar name
        varchar relation
        varchar phone
        varchar photo_storage_key
    }
```

## 2. Parents, previous institution and health
```mermaid
erDiagram
    sd_student ||--|{ sd_parent : "one per relationship"
    sd_student ||--|| sd_previous_institution : has
    sd_student ||--|| sd_health : has
    sd_student ||--o{ sd_health_measurement : "height and weight history"

    sd_student {
        bigint id PK
    }
    sd_parent {
        bigint id PK
        bigint student_id FK "sd_student.id, unique with relationship"
        varchar relationship "parent or guardian relationship, V11"
        varchar full_name
        varchar mobile "indexed with organization_id"
        varchar email
        boolean is_primary
        boolean is_fee_payer
        varchar qualification
        varchar occupation
        varchar organisation_designation
        text annual_income "S"
        text government_id "S"
        varchar address_text
        varchar photo_storage_key
        boolean can_pickup
        text custody_note "S"
        varchar preferred_language
        varchar preferred_channel
    }
    sd_previous_institution {
        bigint id PK
        bigint student_id FK "sd_student.id, unique"
        boolean first_time_admission
        varchar institution_name
        varchar board_or_university
        varchar last_class_completed
        varchar last_year_attended
        varchar tc_number
        date tc_date
        varchar address_city
        varchar medium_of_instruction
        varchar last_result
        varchar reason_for_leaving
        varchar languages_studied
        varchar registration_number
        numeric entrance_score
        text achievements
        varchar co_curricular_interests
        text learning_support_note "S"
    }
    sd_health {
        bigint id PK
        bigint student_id FK "sd_student.id, unique"
        boolean emergency_treatment_consent
        text hospital_doctor_name "S"
        text hospital_doctor_phone "S"
        text allergies "S"
        text chronic_conditions "S"
        text medication "S"
        text vaccination_note "S"
        text vision_hearing_speech "S"
        text disability_type "S"
        text disability_percent "S"
        text disability_certificate_details "S"
        text support_plan "S"
        text dietary_restrictions "S"
        text insurance_provider "S"
        text insurance_policy_number "S"
        text counselling_note "S"
    }
    sd_health_measurement {
        bigint id PK
        bigint student_id FK "sd_student.id"
        date measured_on
        numeric height_cm
        numeric weight_kg
    }
```

## 3. Documents, dropdown lists and custom fields
```mermaid
erDiagram
    sd_student ||--o{ sd_student_document : has
    sd_document_type ||--o{ sd_student_document : "type of"
    sd_student_document ||--o{ sd_document_file : "file versions"
    sd_student ||--o{ sd_custom_field_value : has
    sd_custom_field ||--o{ sd_custom_field_value : "value of"

    sd_student {
        bigint id PK
    }
    sd_document_type {
        bigint id PK
        varchar name UK "with organization_id"
        varchar requirement "M, C or O"
        varchar condition_note
        boolean sensitive
        boolean active
        int sort_order
    }
    sd_student_document {
        bigint id PK
        bigint student_id FK "sd_student.id, unique with document_type_id"
        bigint document_type_id FK "sd_document_type.id"
        varchar document_number
        date issue_date
        date expiry_date
        varchar status "PENDING, UPLOADED, VERIFIED, REJECTED, EXPIRED"
        varchar rejection_reason
        bigint verified_by FK "users.id"
        timestamptz verified_on
    }
    sd_document_file {
        bigint id PK
        bigint student_document_id FK "sd_student_document.id"
        varchar storage_key UK "path in object storage"
        varchar file_name
        varchar content_type
        bigint size_bytes
        varchar checksum
        boolean is_current
        bigint uploaded_by FK "users.id"
        timestamptz uploaded_at
    }
    sd_custom_field {
        bigint id PK
        varchar code UK "with organization_id"
        varchar label
        varchar section
        varchar data_type "TEXT, NUMBER, DATE, DROPDOWN"
        boolean required
        varchar help_text
        varchar default_value
        text options
        boolean sensitive
        boolean retired
        int active_slot UK "1 to 20 per organization, null if retired"
        bigint version
        int sort_order
    }
    sd_custom_field_value {
        bigint id PK
        bigint student_id FK "sd_student.id, unique with custom_field_id"
        bigint custom_field_id FK "sd_custom_field.id"
        text field_value "S when the field is sensitive"
    }
    sd_lookup_value {
        bigint id PK
        bigint organization_id FK "empty = global value"
        varchar list_code "NATIONALITY, MOTHER_TONGUE, BOARD..."
        varchar code
        varchar label
        int sort_order
        boolean active
        bigint version
    }
```
`sd_lookup_value` has no foreign key from other tables. Section tables store the value `code` (for example `nationality_code`), and the service checks it against this list.

## 4. Completion, history and logs
```mermaid
erDiagram
    sd_student ||--o{ sd_completion : "per section"
    sd_student ||--o{ sd_change_log : "field history"
    sd_student ||--o{ sd_access_log : "reveal, preview, download"
    sd_student ||--o{ sd_duplicate_override : "saved despite warning"

    sd_student {
        bigint id PK
    }
    sd_completion {
        bigint id PK
        bigint student_id FK "sd_student.id, unique with section"
        varchar section "includes OVERALL"
        int percent
        text missing_items
    }
    sd_change_log {
        bigint id PK
        bigint organization_id FK "organizations.id"
        bigint student_id FK "sd_student.id"
        varchar section
        varchar field_code
        text old_value "S when sensitive"
        text new_value "S when sensitive"
        varchar reason
        bigint changed_by FK "users.id"
        timestamptz changed_at
    }
    sd_access_log {
        bigint id PK
        bigint organization_id FK "organizations.id"
        bigint user_id FK "users.id"
        bigint student_id FK "sd_student.id"
        varchar action
        varchar section
        varchar field_code
        varchar ip_address
        timestamptz accessed_at
    }
    sd_duplicate_override {
        bigint id PK
        bigint organization_id FK "organizations.id"
        bigint student_id FK "sd_student.id, the new student"
        bigint matched_student_id FK "sd_student.id, the look-alike"
        varchar reason
        bigint overridden_by FK "users.id"
        timestamptz overridden_at
    }
```

## 5. All connections in one list
| From (child) | Column | To (parent) | Kind |
|---|---|---|---|
| sd_student | standard_id | sd_standard.id | many students to one standard |
| sd_student_status_history | student_id | sd_student.id | many to one |
| sd_personal | student_id | sd_student.id | one to one |
| sd_personal | photo_document_id | sd_student_document.id | optional, one to one |
| sd_address | student_id | sd_student.id | one to one |
| sd_parent | student_id | sd_student.id | one or more contacts, unique per relationship |
| sd_emergency_contact | student_id | sd_student.id | one to one |
| sd_pickup_person | student_id | sd_student.id | one to many |
| sd_previous_institution | student_id | sd_student.id | one to one |
| sd_health | student_id | sd_student.id | one to one |
| sd_health_measurement | student_id | sd_student.id | one to many |
| sd_student_document | student_id | sd_student.id | one to many (one per type) |
| sd_student_document | document_type_id | sd_document_type.id | many to one |
| sd_document_file | student_document_id | sd_student_document.id | one to many (versions) |
| sd_custom_field_value | student_id | sd_student.id | one to many |
| sd_custom_field_value | custom_field_id | sd_custom_field.id | many to one |
| sd_completion | student_id | sd_student.id | one to many (one per section) |
| sd_change_log | student_id | sd_student.id | one to many |
| sd_access_log | student_id | sd_student.id | one to many |
| sd_duplicate_override | student_id, matched_student_id | sd_student.id | many to one (twice) |
| every sd_ table | organization_id | organizations.id | tenant owner (empty only for global `sd_lookup_value` rows) |
| status history, document, file, change log, access log, override | changed_by, verified_by, uploaded_by, user_id, overridden_by | users.id | who did it |

**Possible siblings** are not a table: within the same tenant, match `sd_parent.mobile` only for father or mother on both profiles.
**Not in this module:** class, section, teacher, fees, attendance. Those modules keep their own tables and point to `sd_student.id` (Student ID) only.

