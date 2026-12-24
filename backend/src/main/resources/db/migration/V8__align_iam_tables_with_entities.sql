-- ===================================================================
-- V8: Align IAM tables with their JPA entities on a database built only by Flyway.
--     The shared dev/Render database already has these columns (older local runs created them),
--     but a fresh database (for example a new testing environment) did not, so Hibernate schema
--     validation (ddl-auto=validate) refused to start ("missing column [id] in table ...").
--     Idempotent: every statement skips what already exists, so the shared database is unaffected.
-- ===================================================================

-- Mapping tables whose entities use a generated id (existing rows get an id automatically)
ALTER TABLE group_role_mapping ADD COLUMN IF NOT EXISTS id BIGSERIAL;
ALTER TABLE member_role_mapping ADD COLUMN IF NOT EXISTS id BIGSERIAL;
ALTER TABLE membership_group_mapping ADD COLUMN IF NOT EXISTS id BIGSERIAL;
ALTER TABLE role_permissions ADD COLUMN IF NOT EXISTS id BIGSERIAL;

-- OTP verification audit columns (entity extends BaseEntity)
ALTER TABLE otp_verifications ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE otp_verifications ADD COLUMN IF NOT EXISTS created_by BIGINT;
ALTER TABLE otp_verifications ADD COLUMN IF NOT EXISTS updated_by BIGINT;

-- Legacy column from V1: the User entity stores the hash in "password", nothing writes password_hash
ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;

-- User phone details
ALTER TABLE users ADD COLUMN IF NOT EXISTS phone_number VARCHAR(20);
ALTER TABLE users ADD COLUMN IF NOT EXISTS phone_verified BOOLEAN DEFAULT FALSE;
