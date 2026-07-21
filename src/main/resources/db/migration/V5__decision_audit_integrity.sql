ALTER TABLE decision_log ADD COLUMN IF NOT EXISTS actor_id TEXT NOT NULL DEFAULT 'system';
ALTER TABLE decision_log ADD COLUMN IF NOT EXISTS actor_type TEXT NOT NULL DEFAULT 'system';
ALTER TABLE decision_log ADD COLUMN IF NOT EXISTS request_id TEXT;
ALTER TABLE decision_log ADD COLUMN IF NOT EXISTS previous_hash STRING;
ALTER TABLE decision_log ADD COLUMN IF NOT EXISTS decision_hash STRING;
ALTER TABLE decision_log ADD COLUMN IF NOT EXISTS hash_algorithm TEXT NOT NULL DEFAULT 'SHA-256';
ALTER TABLE decision_log ADD COLUMN IF NOT EXISTS integrity_payload JSONB NOT NULL DEFAULT '{}'::JSONB;

CREATE INDEX IF NOT EXISTS decision_log_actor_idx
  ON decision_log (actor_id, decided_at DESC);
