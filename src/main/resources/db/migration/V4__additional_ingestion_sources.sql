ALTER TABLE semantic_memory DROP CONSTRAINT IF EXISTS check_source;
ALTER TABLE semantic_memory DROP CONSTRAINT IF EXISTS semantic_memory_source_check;

ALTER TABLE semantic_memory
  ADD CONSTRAINT semantic_memory_source_check
  CHECK (source IN (
    'past_incident',
    'runbook',
    'postmortem',
    'github_issue',
    'github_runbook',
    'statuspage_incident',
    'slack_export'
  ));
