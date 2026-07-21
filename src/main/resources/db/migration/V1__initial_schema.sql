CREATE TABLE IF NOT EXISTS incidents (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  title TEXT NOT NULL,
  status TEXT NOT NULL CHECK (status IN ('open','closed')) DEFAULT 'open',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS working_memory (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  session_id UUID NOT NULL,
  incident_id UUID NOT NULL REFERENCES incidents(id),
  role TEXT NOT NULL CHECK (role IN ('user','agent')),
  content TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
) WITH (ttl_expire_after = '7 days', ttl_job_cron = '@daily');

CREATE INDEX IF NOT EXISTS working_memory_session_created_idx
  ON working_memory (session_id, created_at DESC);

CREATE TABLE IF NOT EXISTS app_users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  email TEXT NOT NULL UNIQUE,
  display_name TEXT NOT NULL,
  password_hash TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('ENGINEER','ADMIN')) DEFAULT 'ENGINEER',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  last_login_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS app_users_role_idx
  ON app_users (role, created_at DESC);

CREATE TABLE IF NOT EXISTS semantic_memory (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  content TEXT NOT NULL,
  embedding VECTOR(1024) NOT NULL,
  source TEXT NOT NULL CONSTRAINT semantic_memory_source_check CHECK (source IN ('past_incident','runbook','postmortem','github_issue','github_runbook','statuspage_incident','slack_export')),
  importance_score FLOAT NOT NULL DEFAULT 1.0,
  parent_document_id UUID,
  chunk_index INT NOT NULL DEFAULT 0,
  source_url TEXT,
  external_id TEXT,
  title TEXT,
  content_hash STRING,
  metadata JSONB NOT NULL DEFAULT '{}'::JSONB,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  last_accessed TIMESTAMPTZ
);

CREATE VECTOR INDEX IF NOT EXISTS semantic_memory_embedding_idx
  ON semantic_memory (embedding vector_cosine_ops);

CREATE TABLE IF NOT EXISTS decision_log (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  incident_id UUID NOT NULL REFERENCES incidents(id),
  decided_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  action_taken TEXT NOT NULL,
  reasoning TEXT NOT NULL,
  decision_payload JSONB NOT NULL DEFAULT '{}'::JSONB,
  memory_ids_used UUID[] NOT NULL,
  retrieval_trace JSONB NOT NULL DEFAULT '[]'::JSONB,
  actor_id TEXT NOT NULL DEFAULT 'system',
  actor_type TEXT NOT NULL DEFAULT 'system',
  request_id TEXT,
  previous_hash STRING,
  decision_hash STRING,
  hash_algorithm TEXT NOT NULL DEFAULT 'SHA-256',
  integrity_payload JSONB NOT NULL DEFAULT '{}'::JSONB,
  related_decision_id UUID REFERENCES decision_log(id)
);

CREATE INDEX IF NOT EXISTS decision_log_incident_decided_idx
  ON decision_log (incident_id, decided_at DESC);

CREATE INDEX IF NOT EXISTS decision_log_actor_idx
  ON decision_log (actor_id, decided_at DESC);
