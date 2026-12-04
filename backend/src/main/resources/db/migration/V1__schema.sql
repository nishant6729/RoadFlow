-- RoadFlow V1 — schema
-- Chainage is stored as integer metres; display format is "km+m" (12+300 = 12300).

CREATE TABLE IF NOT EXISTS users (
    id              BIGSERIAL PRIMARY KEY,
    email           VARCHAR(150) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    full_name       VARCHAR(150) NOT NULL,
    role            VARCHAR(20)  NOT NULL CHECK (role IN ('ADMIN','CONTRACTOR','ENGINEER','PROJECT_MANAGER')),
    company         VARCHAR(150),
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS packages (
    id                BIGSERIAL PRIMARY KEY,
    code              VARCHAR(20)  NOT NULL UNIQUE,
    name              VARCHAR(200) NOT NULL,
    start_chainage_m  INTEGER NOT NULL CHECK (start_chainage_m >= 0),
    end_chainage_m    INTEGER NOT NULL CHECK (end_chainage_m > start_chainage_m),
    active            BOOLEAN NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS package_assignments (
    id               BIGSERIAL PRIMARY KEY,
    package_id       BIGINT NOT NULL REFERENCES packages(id),
    user_id          BIGINT NOT NULL REFERENCES users(id),
    assignment_role  VARCHAR(20) NOT NULL CHECK (assignment_role IN ('CONTRACTOR','ENGINEER')),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (package_id, user_id, assignment_role)
);

CREATE TABLE IF NOT EXISTS layers (
    id           BIGSERIAL PRIMARY KEY,
    name         VARCHAR(50) NOT NULL,
    code         VARCHAR(10) NOT NULL UNIQUE,
    order_index  INTEGER NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS rfis (
    id                   BIGSERIAL PRIMARY KEY,
    rfi_number           VARCHAR(60) NOT NULL UNIQUE,
    package_id           BIGINT NOT NULL REFERENCES packages(id),
    layer_id             BIGINT NOT NULL REFERENCES layers(id),
    sequence_no          INTEGER NOT NULL,
    revision             INTEGER NOT NULL DEFAULT 0,
    status               VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
                         CHECK (status IN ('DRAFT','SUBMITTED','SCHEDULED','INSPECTED','APPROVED','REJECTED','PARTLY_APPROVED')),
    start_chainage_m     INTEGER NOT NULL,
    end_chainage_m       INTEGER NOT NULL,
    description          VARCHAR(1000),
    created_by_id        BIGINT NOT NULL REFERENCES users(id),
    assigned_engineer_id BIGINT REFERENCES users(id),
    remarks              VARCHAR(1000),
    submitted_at         TIMESTAMPTZ,
    scheduled_at         TIMESTAMPTZ,
    inspected_at         TIMESTAMPTZ,
    decided_at           TIMESTAMPTZ,
    version              BIGINT NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (package_id, layer_id, sequence_no, revision),
    CHECK (start_chainage_m < end_chainage_m)
);
CREATE INDEX IF NOT EXISTS idx_rfis_package_layer ON rfis(package_id, layer_id);
CREATE INDEX IF NOT EXISTS idx_rfis_status ON rfis(status);
CREATE INDEX IF NOT EXISTS idx_rfis_created_by ON rfis(created_by_id);

CREATE TABLE IF NOT EXISTS inspections (
    id           BIGSERIAL PRIMARY KEY,
    rfi_id       BIGINT NOT NULL REFERENCES rfis(id),
    inspector_id BIGINT NOT NULL REFERENCES users(id),
    inspected_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    result       VARCHAR(20) NOT NULL,
    remarks      VARCHAR(1000)
);

CREATE TABLE IF NOT EXISTS approved_segments (
    id               BIGSERIAL PRIMARY KEY,
    rfi_id           BIGINT NOT NULL REFERENCES rfis(id),
    package_id       BIGINT NOT NULL REFERENCES packages(id),
    layer_id         BIGINT NOT NULL REFERENCES layers(id),
    start_chainage_m INTEGER NOT NULL,
    end_chainage_m   INTEGER NOT NULL,
    approved_by_id   BIGINT REFERENCES users(id),
    approved_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (start_chainage_m < end_chainage_m)
);
CREATE INDEX IF NOT EXISTS idx_approved_segments_pkg_layer ON approved_segments(package_id, layer_id);

CREATE TABLE IF NOT EXISTS rejected_segments (
    id               BIGSERIAL PRIMARY KEY,
    rfi_id           BIGINT NOT NULL REFERENCES rfis(id),
    package_id       BIGINT NOT NULL REFERENCES packages(id),
    layer_id         BIGINT NOT NULL REFERENCES layers(id),
    start_chainage_m INTEGER NOT NULL,
    end_chainage_m   INTEGER NOT NULL,
    reason           VARCHAR(1000),
    rejected_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (start_chainage_m < end_chainage_m)
);

CREATE TABLE IF NOT EXISTS progress_plans (
    id                    BIGSERIAL PRIMARY KEY,
    package_id            BIGINT NOT NULL REFERENCES packages(id),
    layer_id              BIGINT NOT NULL REFERENCES layers(id),
    month                 VARCHAR(7) NOT NULL,
    planned_cumulative_km DOUBLE PRECISION NOT NULL CHECK (planned_cumulative_km >= 0),
    created_by_id         BIGINT REFERENCES users(id),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (package_id, layer_id, month)
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT,
    action      VARCHAR(60) NOT NULL,
    entity_type VARCHAR(40) NOT NULL,
    entity_id   BIGINT NOT NULL,
    old_value   VARCHAR(2000),
    new_value   VARCHAR(2000),
    timestamp   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_audit_entity ON audit_logs(entity_type, entity_id);
