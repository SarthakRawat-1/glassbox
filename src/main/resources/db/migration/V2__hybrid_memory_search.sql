ALTER TABLE semantic_memory
  ADD COLUMN IF NOT EXISTS search_vector TSVECTOR
  AS (to_tsvector('english', content)) STORED;

CREATE INDEX IF NOT EXISTS semantic_memory_search_vector_idx
  ON semantic_memory USING GIN (search_vector);

CREATE INDEX IF NOT EXISTS semantic_memory_content_trgm_idx
  ON semantic_memory USING GIN (content gin_trgm_ops);

ALTER TABLE decision_log
  ADD COLUMN IF NOT EXISTS retrieval_trace JSONB NOT NULL DEFAULT '[]'::JSONB;
