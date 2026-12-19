CREATE TABLE api_monitors (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    target_url VARCHAR(2048) NOT NULL,
    http_method VARCHAR(8) NOT NULL,
    interval_seconds INTEGER NOT NULL,
    timeout_millis INTEGER NOT NULL,
    encrypted_request_config TEXT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ssl_expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_api_monitors_method CHECK (http_method IN ('GET', 'POST', 'PUT', 'PATCH', 'DELETE')),
    CONSTRAINT ck_api_monitors_interval CHECK (interval_seconds BETWEEN 30 AND 86400),
    CONSTRAINT ck_api_monitors_timeout CHECK (timeout_millis BETWEEN 1000 AND 30000)
);

CREATE INDEX ix_api_monitors_project_id ON api_monitors(project_id);
CREATE INDEX ix_api_monitors_enabled ON api_monitors(enabled);

CREATE TABLE monitor_checks (
    id UUID PRIMARY KEY,
    monitor_id UUID NOT NULL REFERENCES api_monitors(id) ON DELETE CASCADE,
    http_status INTEGER,
    successful BOOLEAN NOT NULL,
    response_time_millis BIGINT NOT NULL,
    error_details VARCHAR(500),
    checked_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_monitor_checks_response_time CHECK (response_time_millis >= 0)
);

CREATE INDEX ix_monitor_checks_monitor_checked ON monitor_checks(monitor_id, checked_at DESC);
