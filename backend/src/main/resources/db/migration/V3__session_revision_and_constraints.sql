ALTER TABLE refresh_sessions ADD COLUMN auth_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE training_registrations ADD CONSTRAINT ck_booking_code CHECK (length(trim(code)) > 0);
ALTER TABLE training_registrations ADD CONSTRAINT ck_booking_name CHECK (length(trim(training_name)) > 0);
ALTER TABLE training_registrations ADD CONSTRAINT ck_booking_trainer CHECK (length(trim(trainer_name)) > 0);
ALTER TABLE training_registrations ADD CONSTRAINT ck_booking_category CHECK (length(trim(category)) > 0);
ALTER TABLE members ADD CONSTRAINT ck_member_name CHECK (length(trim(full_name)) > 0);
