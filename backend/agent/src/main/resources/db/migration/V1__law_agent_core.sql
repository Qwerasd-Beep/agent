CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE law_users (
    id UUID PRIMARY KEY,
    username VARCHAR(80) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('USER', 'ADMIN')),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE law_cases (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES law_users(id),
    title VARCHAR(160) NOT NULL,
    dispute_type VARCHAR(40) NOT NULL,
    status VARCHAR(30) NOT NULL,
    facts JSONB NOT NULL DEFAULT '{}'::jsonb,
    deleted_at TIMESTAMPTZ,
    purge_after TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_law_cases_user_updated
    ON law_cases(user_id, updated_at DESC)
    WHERE deleted_at IS NULL;

CREATE TABLE law_materials (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL REFERENCES law_cases(id) ON DELETE CASCADE,
    original_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(120) NOT NULL,
    size_bytes BIGINT NOT NULL,
    storage_path TEXT NOT NULL,
    extracted_text TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_law_materials_case ON law_materials(case_id, created_at);

CREATE TABLE law_messages (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL REFERENCES law_cases(id) ON DELETE CASCADE,
    role VARCHAR(20) NOT NULL CHECK (role IN ('USER', 'ASSISTANT', 'SYSTEM')),
    content TEXT NOT NULL,
    citations JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_law_messages_case_created ON law_messages(case_id, created_at);

CREATE TABLE law_sources (
    id UUID PRIMARY KEY,
    title VARCHAR(240) NOT NULL,
    document_number VARCHAR(120),
    issuer VARCHAR(180) NOT NULL,
    jurisdiction VARCHAR(80) NOT NULL DEFAULT '中国大陆',
    article VARCHAR(120) NOT NULL,
    excerpt TEXT NOT NULL,
    official_url TEXT,
    effective_at DATE,
    version_hash VARCHAR(64) NOT NULL,
    reviewed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX idx_law_sources_version_article
    ON law_sources(version_hash, article);

CREATE TABLE law_knowledge (
    id UUID PRIMARY KEY,
    content TEXT NOT NULL,
    metadata JSONB NOT NULL,
    embedding vector(1024) NOT NULL
);

CREATE INDEX idx_law_knowledge_hnsw
    ON law_knowledge USING hnsw (embedding vector_cosine_ops);

CREATE TABLE law_documents (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL REFERENCES law_cases(id) ON DELETE CASCADE,
    template_type VARCHAR(40) NOT NULL,
    title VARCHAR(180) NOT NULL,
    content TEXT NOT NULL,
    docx_path TEXT NOT NULL,
    pdf_path TEXT NOT NULL,
    version INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_law_documents_case_created ON law_documents(case_id, created_at DESC);

CREATE TABLE law_audit_events (
    id UUID PRIMARY KEY,
    user_id UUID,
    case_id UUID,
    action VARCHAR(80) NOT NULL,
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_law_audit_user_created ON law_audit_events(user_id, created_at DESC);
