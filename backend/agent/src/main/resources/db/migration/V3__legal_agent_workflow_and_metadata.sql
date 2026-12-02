ALTER TABLE law_sources
    ADD COLUMN IF NOT EXISTS source_level VARCHAR(40) NOT NULL DEFAULT 'LAW',
    ADD COLUMN IF NOT EXISTS topics JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS region VARCHAR(80) NOT NULL DEFAULT '全国',
    ADD COLUMN IF NOT EXISTS effective_to DATE,
    ADD COLUMN IF NOT EXISTS review_status VARCHAR(30) NOT NULL DEFAULT 'REVIEWED',
    ADD COLUMN IF NOT EXISTS parent_source_id UUID,
    ADD COLUMN IF NOT EXISTS chunk_index INTEGER NOT NULL DEFAULT 0;

CREATE TABLE law_workflows (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL REFERENCES law_cases(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES law_users(id),
    goal TEXT NOT NULL,
    state VARCHAR(30) NOT NULL,
    current_step INTEGER NOT NULL DEFAULT 0,
    max_steps INTEGER NOT NULL DEFAULT 8,
    result JSONB NOT NULL DEFAULT '{}'::jsonb,
    error_message TEXT,
    started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_law_workflows_case_updated
    ON law_workflows(case_id, updated_at DESC);

CREATE TABLE law_workflow_steps (
    id UUID PRIMARY KEY,
    workflow_id UUID NOT NULL REFERENCES law_workflows(id) ON DELETE CASCADE,
    step_number INTEGER NOT NULL,
    action VARCHAR(60) NOT NULL,
    status VARCHAR(30) NOT NULL,
    input JSONB NOT NULL DEFAULT '{}'::jsonb,
    output JSONB NOT NULL DEFAULT '{}'::jsonb,
    error_message TEXT,
    started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at TIMESTAMPTZ,
    UNIQUE(workflow_id, step_number)
);

CREATE INDEX idx_law_workflow_steps_workflow
    ON law_workflow_steps(workflow_id, step_number);

CREATE TABLE law_mcp_servers (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    transport VARCHAR(30) NOT NULL,
    endpoint TEXT,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    reviewed BOOLEAN NOT NULL DEFAULT FALSE,
    allowed_tools JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE law_mcp_audit_events (
    id UUID PRIMARY KEY,
    user_id UUID,
    case_id UUID,
    server_name VARCHAR(120) NOT NULL,
    tool_name VARCHAR(160) NOT NULL,
    status VARCHAR(30) NOT NULL,
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_law_mcp_audit_created
    ON law_mcp_audit_events(created_at DESC);
