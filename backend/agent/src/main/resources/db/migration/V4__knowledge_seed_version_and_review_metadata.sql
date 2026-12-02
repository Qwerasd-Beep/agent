ALTER TABLE law_sources
    ADD COLUMN IF NOT EXISTS seed_corpus BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE IF NOT EXISTS law_knowledge_seed_versions (
    name VARCHAR(120) PRIMARY KEY,
    version INTEGER NOT NULL,
    applied_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_law_sources_reviewed_active
    ON law_sources(reviewed, effective_at, effective_to);
