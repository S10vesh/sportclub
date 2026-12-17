-- Extend the KR1 schema without replacing its IDs, columns or existing records.
ALTER TABLE members ADD COLUMN uuid UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE members ADD CONSTRAINT uq_member_uuid UNIQUE(uuid);
ALTER TABLE members ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE training_registrations ADD COLUMN uuid UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE training_registrations ADD CONSTRAINT uq_booking_uuid UNIQUE(uuid);
ALTER TABLE training_registrations ADD COLUMN code VARCHAR(64);
UPDATE training_registrations SET code = 'FIT-' || id;
ALTER TABLE training_registrations ALTER COLUMN code SET NOT NULL;
ALTER TABLE training_registrations ALTER COLUMN code SET DEFAULT ('FIT-' || gen_random_uuid()::text);
ALTER TABLE training_registrations ADD CONSTRAINT uq_booking_code UNIQUE(code);
ALTER TABLE training_registrations ADD COLUMN personal BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE training_registrations ADD COLUMN archived BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE training_registrations ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE training_registrations ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
UPDATE training_registrations SET updated_at = created_at;

CREATE TABLE user_accounts (
    id UUID PRIMARY KEY,
    email VARCHAR(120) NOT NULL UNIQUE CHECK(email = lower(email)),
    name VARCHAR(120) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT true,
    must_change_password BOOLEAN NOT NULL DEFAULT true,
    failed_attempts INTEGER NOT NULL DEFAULT 0 CHECK(failed_attempts >= 0),
    locked_until TIMESTAMP WITH TIME ZONE,
    auth_version BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE roles (name VARCHAR(20) PRIMARY KEY);
INSERT INTO roles(name) VALUES ('VIEWER'),('EDITOR'),('ADMIN');
CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
    role VARCHAR(20) NOT NULL REFERENCES roles(name),
    PRIMARY KEY(user_id, role)
);
CREATE TABLE refresh_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT false
);
CREATE TABLE booking_tags (
    booking_id UUID NOT NULL REFERENCES training_registrations(uuid) ON DELETE CASCADE,
    tag VARCHAR(40) NOT NULL CHECK(length(trim(tag)) > 0),
    PRIMARY KEY(booking_id, tag)
);
CREATE TABLE booking_notes (
    id UUID PRIMARY KEY,
    booking_id UUID NOT NULL REFERENCES training_registrations(uuid) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES user_accounts(id),
    text VARCHAR(2000) NOT NULL CHECK(length(trim(text)) > 0),
    pinned BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE audit_events (
    id UUID PRIMARY KEY,
    actor VARCHAR(120) NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    entity_type VARCHAR(40) NOT NULL,
    entity_id UUID,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    description VARCHAR(500) NOT NULL,
    correlation_id VARCHAR(64) NOT NULL
);
-- Persistent, owner-bound preview: apply never trusts rows submitted by the client.
CREATE TABLE import_previews (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES user_accounts(id),
    mode VARCHAR(20) NOT NULL CHECK(mode IN ('NEW_ONLY','UPSERT')),
    csv_text TEXT NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    applied BOOLEAN NOT NULL DEFAULT false
);
CREATE INDEX ix_booking_member ON training_registrations(member_id);
CREATE INDEX ix_booking_status_archive ON training_registrations(archived,status);
CREATE INDEX ix_booking_date ON training_registrations(training_date,start_time);
CREATE INDEX ix_booking_duration ON training_registrations(duration_minutes);
CREATE INDEX ix_booking_personal ON training_registrations(personal);
CREATE INDEX ix_booking_training_name ON training_registrations(lower(training_name));
CREATE INDEX ix_booking_trainer_name ON training_registrations(lower(trainer_name));
CREATE INDEX ix_tags_tag ON booking_tags(tag);
CREATE INDEX ix_notes_booking ON booking_notes(booking_id,pinned,created_at);
CREATE INDEX ix_refresh_user ON refresh_sessions(user_id);
CREATE INDEX ix_refresh_expiry ON refresh_sessions(expires_at);
CREATE INDEX ix_audit_time ON audit_events(occurred_at);
CREATE INDEX ix_audit_actor ON audit_events(actor);
CREATE INDEX ix_audit_type ON audit_events(event_type);
CREATE INDEX ix_import_expiry ON import_previews(expires_at);
