CREATE TABLE IF NOT EXISTS goals (id UUID PRIMARY KEY, owner_id VARCHAR(128) NOT NULL, payload JSONB NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now());
CREATE INDEX IF NOT EXISTS idx_goals_owner_updated ON goals(owner_id, updated_at DESC);
CREATE TABLE IF NOT EXISTS goal_groups (id UUID PRIMARY KEY, owner_id VARCHAR(128) NOT NULL, payload JSONB NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now());
CREATE INDEX IF NOT EXISTS idx_groups_owner ON goal_groups(owner_id);
CREATE TABLE IF NOT EXISTS progress_journal (id UUID PRIMARY KEY, owner_id VARCHAR(128) NOT NULL, payload JSONB NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now());
CREATE INDEX IF NOT EXISTS idx_journal_owner_created ON progress_journal(owner_id, created_at DESC);
