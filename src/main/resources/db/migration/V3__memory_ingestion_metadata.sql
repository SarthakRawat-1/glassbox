ALTER TABLE semantic_memory
  ADD COLUMN IF NOT EXISTS parent_document_id UUID,
  ADD COLUMN IF NOT EXISTS chunk_index INT NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS source_url TEXT,
  ADD COLUMN IF NOT EXISTS external_id TEXT,
  ADD COLUMN IF NOT EXISTS title TEXT,
  ADD COLUMN IF NOT EXISTS content_hash STRING,
  ADD COLUMN IF NOT EXISTS metadata JSONB NOT NULL DEFAULT '{}'::JSONB;

CREATE UNIQUE INDEX IF NOT EXISTS semantic_memory_content_hash_idx
  ON semantic_memory (content_hash)
  WHERE content_hash IS NOT NULL;

CREATE INDEX IF NOT EXISTS semantic_memory_parent_document_idx
  ON semantic_memory (parent_document_id, chunk_index);

CREATE INDEX IF NOT EXISTS semantic_memory_metadata_idx
  ON semantic_memory USING GIN (metadata);
