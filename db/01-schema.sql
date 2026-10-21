CREATE TABLE IF NOT EXISTS members (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    phone VARCHAR(30) NOT NULL UNIQUE,
    email VARCHAR(120) NOT NULL UNIQUE,
    membership_type VARCHAR(30) NOT NULL CHECK (membership_type IN ('BASIC','PREMIUM','ANNUAL')),
    active BOOLEAN NOT NULL DEFAULT true
);
CREATE TABLE IF NOT EXISTS training_registrations (
    id BIGSERIAL PRIMARY KEY,
    member_id BIGINT NOT NULL REFERENCES members(id) ON DELETE RESTRICT,
    training_name VARCHAR(120) NOT NULL,
    trainer_name VARCHAR(120) NOT NULL,
    training_date DATE NOT NULL,
    start_time TIME NOT NULL,
    duration_minutes INTEGER NOT NULL CHECK (duration_minutes BETWEEN 30 AND 240),
    status VARCHAR(30) NOT NULL CHECK (status IN ('PLANNED','CONFIRMED','COMPLETED','CANCELLED')),
    category VARCHAR(40) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
