INSERT INTO roles(name) VALUES ('CLIENT');
ALTER TABLE user_accounts ADD COLUMN member_id BIGINT REFERENCES members(id);
ALTER TABLE user_accounts ADD CONSTRAINT uq_user_member UNIQUE(member_id);

CREATE TABLE membership_plans (
    id UUID PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NOT NULL,
    membership_type VARCHAR(30) NOT NULL CHECK(membership_type IN ('BASIC','PREMIUM','ANNUAL')),
    price NUMERIC(12,2) NOT NULL CHECK(price > 0),
    duration_days INTEGER NOT NULL CHECK(duration_days BETWEEN 1 AND 3660),
    visit_limit INTEGER CHECK(visit_limit > 0),
    active BOOLEAN NOT NULL DEFAULT true
);
INSERT INTO membership_plans(id,code,name,description,membership_type,price,duration_days,visit_limit) VALUES
('10000000-0000-4000-8000-000000000001','BASIC_MONTH','Базовый','8 посещений фитнес-клуба в течение 30 дней.','BASIC',1490.00,30,8),
('10000000-0000-4000-8000-000000000002','PREMIUM_MONTH','Премиум','Безлимитные посещения клуба на 30 дней.','PREMIUM',2990.00,30,NULL),
('10000000-0000-4000-8000-000000000003','ANNUAL_YEAR','Годовой','Безлимитные посещения на 365 дней.','ANNUAL',24990.00,365,NULL);

CREATE TABLE membership_orders (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES user_accounts(id),
    member_id BIGINT NOT NULL REFERENCES members(id),
    plan_id UUID NOT NULL REFERENCES membership_plans(id),
    request_key UUID NOT NULL,
    plan_name VARCHAR(120) NOT NULL,
    membership_type VARCHAR(30) NOT NULL,
    duration_days INTEGER NOT NULL CHECK(duration_days > 0),
    visit_limit INTEGER,
    amount NUMERIC(12,2) NOT NULL CHECK(amount > 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'RUB' CHECK(currency='RUB'),
    status VARCHAR(20) NOT NULL CHECK(status IN ('CREATED','PENDING','SUCCEEDED','CANCELED')),
    provider VARCHAR(30) NOT NULL DEFAULT 'YOOKASSA_TEST' CHECK(provider='YOOKASSA_TEST'),
    provider_payment_id VARCHAR(64) UNIQUE,
    checkout_url VARCHAR(2048),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    paid_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_order_request UNIQUE(owner_id,request_key)
);
CREATE TABLE client_memberships (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES user_accounts(id),
    member_id BIGINT NOT NULL REFERENCES members(id),
    order_id UUID NOT NULL UNIQUE REFERENCES membership_orders(id),
    plan_name VARCHAR(120) NOT NULL,
    membership_type VARCHAR(30) NOT NULL,
    visit_limit INTEGER,
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CHECK(expires_at > starts_at)
);
CREATE INDEX ix_orders_owner_created ON membership_orders(owner_id,created_at);
CREATE INDEX ix_orders_status ON membership_orders(status);
CREATE INDEX ix_membership_member_expiry ON client_memberships(member_id,expires_at);
CREATE INDEX ix_membership_owner ON client_memberships(owner_id);
