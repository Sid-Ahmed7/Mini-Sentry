-- V1 : schéma initial

CREATE TABLE project (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name           VARCHAR(255) NOT NULL,
    public_key     VARCHAR(255) NOT NULL UNIQUE,
    token_hash     VARCHAR(255) NOT NULL,
    origins        VARCHAR(255) NOT NULL DEFAULT '',
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    repository_name VARCHAR(255),
    repository_url  VARCHAR(500)
);

CREATE TABLE issue (
    id                  UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID         NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    fingerprints        TEXT         NOT NULL,
    type                VARCHAR(100) NOT NULL,
    title               TEXT         NOT NULL,
    source_location     VARCHAR(500),
    status              VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    regression          BOOLEAN      NOT NULL DEFAULT FALSE,
    event_count         BIGINT       NOT NULL DEFAULT 0,
    first_seen          TIMESTAMPTZ  NOT NULL,
    last_seen           TIMESTAMPTZ  NOT NULL,
    last_release        VARCHAR(100),
    resolved_in_release VARCHAR(100)
);

CREATE INDEX idx_issue_project_status ON issue (project_id, status);
CREATE INDEX idx_issue_last_seen      ON issue (last_seen DESC);
CREATE INDEX idx_issue_fingerprint    ON issue (project_id, fingerprints);

CREATE TABLE occurrence (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    issue_id    UUID         NOT NULL REFERENCES issue(id) ON DELETE CASCADE,
    received_at TIMESTAMPTZ  NOT NULL,
    app_release VARCHAR(100),
    payload     TEXT         NOT NULL
);

CREATE INDEX idx_occurrence_issue ON occurrence (issue_id, received_at DESC);

CREATE TABLE source_map (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id  UUID         NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    app_release VARCHAR(100) NOT NULL,
    file        VARCHAR(500) NOT NULL,
    content     TEXT         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_source_map UNIQUE (project_id, app_release, file)
);

CREATE INDEX idx_source_map_lookup ON source_map (project_id, app_release, file);

CREATE TABLE member (
    id                  UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    username            VARCHAR(50)  NOT NULL UNIQUE,
    password_hash       VARCHAR(255) NOT NULL,
    role                VARCHAR(20)  NOT NULL DEFAULT 'VIEWER',
    enabled             BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    github_id           VARCHAR(50)  UNIQUE,
    github_login        VARCHAR(100),
    github_access_token VARCHAR(255)
);
