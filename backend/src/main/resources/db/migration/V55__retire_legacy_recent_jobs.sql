UPDATE pool_activity_sync_job
SET status = 'SKIPPED',
    last_error = 'Retired by per-pool Recent checkpoint migration',
    updated_at = CURRENT_TIMESTAMP(6)
WHERE job_type = 'RECENT'
  AND status IN ('PENDING', 'RETRY_WAIT');
