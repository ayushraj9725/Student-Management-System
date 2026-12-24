-- ===================================================================
-- V7: Student Directory (module STUDENT_MANAGEMENT), tables prefixed sd_.
--     Plain portable SQL (runs on PostgreSQL and H2). Every statement is idempotent because
--     development and deployed servers can share one database.
--     Design: docs/student_management/architecture/01_student_directory_design.md
--     "(S)" in comments = value is passed through the app's sensitive-text converter (TEXT).
-- ===================================================================

-- Institution type: SCHOOL or COLLEGE (existing tenants are schools)
ALTER TABLE organizations ADD COLUMN IF NOT EXISTS institution_type VARCHAR(10) NOT NULL DEFAULT 'SCHOOL';

-- ---------- Core ----------
CREATE TABLE IF NOT EXISTS sd_standard (
    id BIGSERIAL CONSTRAINT pk_sd_standard PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    name VARCHAR(100) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_standard_name ON sd_standard(organization_id, name);

CREATE TABLE IF NOT EXISTS sd_student (
    id BIGSERIAL CONSTRAINT pk_sd_student PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_code VARCHAR(20) NOT NULL,
    admission_number VARCHAR(50),
    status VARCHAR(20) NOT NULL DEFAULT 'APPLICANT',
    standard_id BIGINT NOT NULL REFERENCES sd_standard(id),
    first_name VARCHAR(100) NOT NULL,
    middle_name VARCHAR(100),
    last_name VARCHAR(100),
    single_name BOOLEAN NOT NULL DEFAULT FALSE,
    full_name VARCHAR(300) NOT NULL,
    date_of_birth DATE NOT NULL,
    gender VARCHAR(20) NOT NULL,
    completion_percent INT NOT NULL DEFAULT 0,
    ready_for_registration BOOLEAN NOT NULL DEFAULT FALSE,
    medical_alert BOOLEAN NOT NULL DEFAULT FALSE,
    exit_date DATE,
    pseudonymised_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    CONSTRAINT ck_sd_student_status CHECK (status IN ('APPLICANT','ACTIVE','INACTIVE','TC_ISSUED','PASSED_OUT','WITHDRAWN')),
    CONSTRAINT ck_sd_student_percent CHECK (completion_percent BETWEEN 0 AND 100)
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_student_code ON sd_student(student_code);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_student_admission ON sd_student(organization_id, admission_number);
CREATE INDEX IF NOT EXISTS ix_sd_student_org_status ON sd_student(organization_id, status);
CREATE INDEX IF NOT EXISTS ix_sd_student_org_standard ON sd_student(organization_id, standard_id);
CREATE INDEX IF NOT EXISTS ix_sd_student_org_name ON sd_student(organization_id, last_name, first_name);
CREATE INDEX IF NOT EXISTS ix_sd_student_org_dob ON sd_student(organization_id, date_of_birth);
CREATE INDEX IF NOT EXISTS ix_sd_student_exit ON sd_student(exit_date);

CREATE TABLE IF NOT EXISTS sd_student_status_history (
    id BIGSERIAL CONSTRAINT pk_sd_student_status_history PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    from_status VARCHAR(20),
    to_status VARCHAR(20) NOT NULL,
    reason VARCHAR(500),
    changed_by BIGINT NOT NULL REFERENCES users(id),
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_sd_status_hist_student ON sd_student_status_history(student_id, changed_at);
CREATE INDEX IF NOT EXISTS ix_sd_status_hist_user ON sd_student_status_history(changed_by);

-- ---------- Documents (created before sd_personal, which links to a photo document) ----------
CREATE TABLE IF NOT EXISTS sd_document_type (
    id BIGSERIAL CONSTRAINT pk_sd_document_type PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    name VARCHAR(100) NOT NULL,
    requirement VARCHAR(1) NOT NULL,
    condition_note VARCHAR(300),
    sensitive BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    CONSTRAINT ck_sd_doctype_requirement CHECK (requirement IN ('M','C','O'))
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_doctype_name ON sd_document_type(organization_id, name);

CREATE TABLE IF NOT EXISTS sd_student_document (
    id BIGSERIAL CONSTRAINT pk_sd_student_document PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    document_type_id BIGINT NOT NULL REFERENCES sd_document_type(id),
    document_number VARCHAR(100),
    issue_date DATE,
    expiry_date DATE,
    status VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    rejection_reason VARCHAR(500),
    verified_by BIGINT REFERENCES users(id),
    verified_on TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    CONSTRAINT ck_sd_studoc_status CHECK (status IN ('PENDING','UPLOADED','VERIFIED','REJECTED','EXPIRED'))
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_studoc_student_type ON sd_student_document(student_id, document_type_id);
CREATE INDEX IF NOT EXISTS ix_sd_studoc_type ON sd_student_document(document_type_id);
CREATE INDEX IF NOT EXISTS ix_sd_studoc_org_status ON sd_student_document(organization_id, status);
CREATE INDEX IF NOT EXISTS ix_sd_studoc_verified_by ON sd_student_document(verified_by);

CREATE TABLE IF NOT EXISTS sd_document_file (
    id BIGSERIAL CONSTRAINT pk_sd_document_file PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_document_id BIGINT NOT NULL REFERENCES sd_student_document(id),
    storage_key VARCHAR(400) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL,
    checksum VARCHAR(64) NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    uploaded_by BIGINT NOT NULL REFERENCES users(id),
    uploaded_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_docfile_key ON sd_document_file(storage_key);
CREATE INDEX IF NOT EXISTS ix_sd_docfile_document ON sd_document_file(student_document_id, is_current);
CREATE INDEX IF NOT EXISTS ix_sd_docfile_uploaded_by ON sd_document_file(uploaded_by);

-- ---------- Profile sections ----------
CREATE TABLE IF NOT EXISTS sd_personal (
    id BIGSERIAL CONSTRAINT pk_sd_personal PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    name_as_per_govt_id VARCHAR(300),
    nickname VARCHAR(100),
    name_local_script VARCHAR(300),
    dob_in_words VARCHAR(300),
    nationality_code VARCHAR(40),
    mother_tongue_code VARCHAR(40),
    place_of_birth VARCHAR(200),
    religion TEXT,              -- (S)
    social_category TEXT,       -- (S)
    minority_status TEXT,       -- (S)
    blood_group TEXT,           -- (S)
    identification_marks VARCHAR(500),
    special_needs TEXT,         -- (S)
    special_needs_type TEXT,    -- (S)
    birth_certificate_number VARCHAR(50),
    government_id TEXT,         -- (S)
    pen TEXT,                   -- (S)
    apaar TEXT,                 -- (S)
    student_mobile VARCHAR(20),
    student_email VARCHAR(150),
    photo_document_id BIGINT REFERENCES sd_student_document(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_personal_student ON sd_personal(student_id);
CREATE INDEX IF NOT EXISTS ix_sd_personal_photo ON sd_personal(photo_document_id);

CREATE TABLE IF NOT EXISTS sd_address (
    id BIGSERIAL CONSTRAINT pk_sd_address PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    current_line1 VARCHAR(200),
    current_line2 VARCHAR(200),
    current_city VARCHAR(100),
    current_district VARCHAR(100),
    current_state VARCHAR(100),
    current_pin_code VARCHAR(12),
    current_country VARCHAR(100),
    permanent_same_as_current BOOLEAN NOT NULL DEFAULT TRUE,
    permanent_line1 VARCHAR(200),
    permanent_line2 VARCHAR(200),
    permanent_city VARCHAR(100),
    permanent_district VARCHAR(100),
    permanent_state VARCHAR(100),
    permanent_pin_code VARCHAR(12),
    permanent_country VARCHAR(100),
    residence_type VARCHAR(20),
    urban_rural VARCHAR(10),
    map_latitude NUMERIC(9,6),
    map_longitude NUMERIC(9,6),
    alternate_contact_number VARCHAR(20),
    family_email VARCHAR(150),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_address_student ON sd_address(student_id);

CREATE TABLE IF NOT EXISTS sd_parent (
    id BIGSERIAL CONSTRAINT pk_sd_parent PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    relationship VARCHAR(10) NOT NULL,
    full_name VARCHAR(200),
    mobile VARCHAR(20),
    email VARCHAR(150),
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    is_fee_payer BOOLEAN NOT NULL DEFAULT FALSE,
    qualification VARCHAR(100),
    occupation VARCHAR(100),
    organisation_designation VARCHAR(200),
    annual_income TEXT,         -- (S)
    government_id TEXT,         -- (S)
    address_text VARCHAR(500),
    photo_storage_key VARCHAR(400),
    can_pickup BOOLEAN NOT NULL DEFAULT FALSE,
    custody_note TEXT,          -- (S)
    preferred_language VARCHAR(30),
    preferred_channel VARCHAR(20),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    CONSTRAINT ck_sd_parent_relationship CHECK (relationship IN ('FATHER','MOTHER'))
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_parent_student_rel ON sd_parent(student_id, relationship);
CREATE INDEX IF NOT EXISTS ix_sd_parent_org_mobile ON sd_parent(organization_id, mobile);

CREATE TABLE IF NOT EXISTS sd_emergency_contact (
    id BIGSERIAL CONSTRAINT pk_sd_emergency_contact PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    name VARCHAR(200),
    relation VARCHAR(50),
    phone VARCHAR(20),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_emergency_student ON sd_emergency_contact(student_id);

CREATE TABLE IF NOT EXISTS sd_pickup_person (
    id BIGSERIAL CONSTRAINT pk_sd_pickup_person PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    name VARCHAR(200) NOT NULL,
    relation VARCHAR(50),
    phone VARCHAR(20),
    photo_storage_key VARCHAR(400),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE INDEX IF NOT EXISTS ix_sd_pickup_student ON sd_pickup_person(student_id);

CREATE TABLE IF NOT EXISTS sd_previous_institution (
    id BIGSERIAL CONSTRAINT pk_sd_previous_institution PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    first_time_admission BOOLEAN,
    institution_name VARCHAR(200),
    board_or_university VARCHAR(100),
    last_class_completed VARCHAR(100),
    last_year_attended VARCHAR(20),
    tc_number VARCHAR(50),
    tc_date DATE,
    address_city VARCHAR(300),
    medium_of_instruction VARCHAR(50),
    last_result VARCHAR(100),
    reason_for_leaving VARCHAR(500),
    languages_studied VARCHAR(300),
    registration_number VARCHAR(100),
    entrance_score NUMERIC(6,2),
    achievements TEXT,
    co_curricular_interests VARCHAR(500),
    learning_support_note TEXT, -- (S)
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_previous_student ON sd_previous_institution(student_id);

CREATE TABLE IF NOT EXISTS sd_health (
    id BIGSERIAL CONSTRAINT pk_sd_health PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    emergency_treatment_consent BOOLEAN,
    hospital_doctor_name TEXT,              -- (S)
    hospital_doctor_phone TEXT,             -- (S)
    allergies TEXT,                         -- (S)
    chronic_conditions TEXT,                -- (S)
    medication TEXT,                        -- (S)
    vaccination_note TEXT,                  -- (S)
    vision_hearing_speech TEXT,             -- (S)
    disability_type TEXT,                   -- (S)
    disability_percent TEXT,                -- (S)
    disability_certificate_details TEXT,    -- (S)
    support_plan TEXT,                      -- (S)
    dietary_restrictions TEXT,              -- (S)
    insurance_provider TEXT,                -- (S)
    insurance_policy_number TEXT,           -- (S)
    counselling_note TEXT,                  -- (S)
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_health_student ON sd_health(student_id);

CREATE TABLE IF NOT EXISTS sd_health_measurement (
    id BIGSERIAL CONSTRAINT pk_sd_health_measurement PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    measured_on DATE NOT NULL,
    height_cm NUMERIC(5,1),
    weight_kg NUMERIC(5,1),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE INDEX IF NOT EXISTS ix_sd_measure_student ON sd_health_measurement(student_id, measured_on);

-- ---------- Dropdown lists and custom fields ----------
CREATE TABLE IF NOT EXISTS sd_lookup_value (
    id BIGSERIAL CONSTRAINT pk_sd_lookup_value PRIMARY KEY,
    organization_id BIGINT REFERENCES organizations(id),   -- empty = global value
    list_code VARCHAR(40) NOT NULL,
    code VARCHAR(40) NOT NULL,
    label VARCHAR(150) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_lookup ON sd_lookup_value(organization_id, list_code, code);
CREATE INDEX IF NOT EXISTS ix_sd_lookup_list ON sd_lookup_value(list_code, organization_id);

CREATE TABLE IF NOT EXISTS sd_custom_field (
    id BIGSERIAL CONSTRAINT pk_sd_custom_field PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    code VARCHAR(50) NOT NULL,
    label VARCHAR(100) NOT NULL,
    section VARCHAR(30) NOT NULL,
    data_type VARCHAR(10) NOT NULL,
    required BOOLEAN NOT NULL DEFAULT FALSE,
    help_text VARCHAR(300),
    default_value VARCHAR(200),
    options TEXT,
    sensitive BOOLEAN NOT NULL DEFAULT FALSE,
    retired BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    CONSTRAINT ck_sd_cfield_type CHECK (data_type IN ('TEXT','NUMBER','DATE','DROPDOWN'))
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_cfield_code ON sd_custom_field(organization_id, code);

CREATE TABLE IF NOT EXISTS sd_custom_field_value (
    id BIGSERIAL CONSTRAINT pk_sd_custom_field_value PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    custom_field_id BIGINT NOT NULL REFERENCES sd_custom_field(id),
    field_value TEXT,           -- (S) when the field is sensitive
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_cvalue_student_field ON sd_custom_field_value(student_id, custom_field_id);
CREATE INDEX IF NOT EXISTS ix_sd_cvalue_field ON sd_custom_field_value(custom_field_id);

-- ---------- Completion, history and logs ----------
CREATE TABLE IF NOT EXISTS sd_completion (
    id BIGSERIAL CONSTRAINT pk_sd_completion PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    section VARCHAR(30) NOT NULL,
    percent INT NOT NULL,
    missing_items TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    CONSTRAINT ck_sd_completion_percent CHECK (percent BETWEEN 0 AND 100)
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_completion_student_section ON sd_completion(student_id, section);
CREATE INDEX IF NOT EXISTS ix_sd_completion_report ON sd_completion(organization_id, section, percent);

-- Append-only: the application never updates or deletes rows in the next three tables.
CREATE TABLE IF NOT EXISTS sd_change_log (
    id BIGSERIAL CONSTRAINT pk_sd_change_log PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    section VARCHAR(30) NOT NULL,
    field_code VARCHAR(80) NOT NULL,
    old_value TEXT,             -- (S) when the field is sensitive
    new_value TEXT,             -- (S) when the field is sensitive
    reason VARCHAR(500),
    changed_by BIGINT NOT NULL REFERENCES users(id),
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_sd_changelog_student ON sd_change_log(student_id, changed_at);
CREATE INDEX IF NOT EXISTS ix_sd_changelog_user ON sd_change_log(changed_by);

CREATE TABLE IF NOT EXISTS sd_access_log (
    id BIGSERIAL CONSTRAINT pk_sd_access_log PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    user_id BIGINT NOT NULL REFERENCES users(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    action VARCHAR(20) NOT NULL,
    section VARCHAR(30),
    field_code VARCHAR(80),
    ip_address VARCHAR(45),
    accessed_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_sd_accesslog_org_time ON sd_access_log(organization_id, accessed_at);
CREATE INDEX IF NOT EXISTS ix_sd_accesslog_student ON sd_access_log(student_id, accessed_at);
CREATE INDEX IF NOT EXISTS ix_sd_accesslog_user ON sd_access_log(user_id, accessed_at);

CREATE TABLE IF NOT EXISTS sd_duplicate_override (
    id BIGSERIAL CONSTRAINT pk_sd_duplicate_override PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    student_id BIGINT NOT NULL REFERENCES sd_student(id),
    matched_student_id BIGINT NOT NULL REFERENCES sd_student(id),
    reason VARCHAR(500) NOT NULL,
    overridden_by BIGINT NOT NULL REFERENCES users(id),
    overridden_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_sd_dupover_student ON sd_duplicate_override(student_id);
CREATE INDEX IF NOT EXISTS ix_sd_dupover_matched ON sd_duplicate_override(matched_student_id);
CREATE INDEX IF NOT EXISTS ix_sd_dupover_user ON sd_duplicate_override(overridden_by);

