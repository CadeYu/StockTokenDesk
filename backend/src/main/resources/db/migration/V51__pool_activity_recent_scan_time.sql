ALTER TABLE pool_activity_sync_job
    ADD COLUMN scanned_through_at TIMESTAMP(6) NULL AFTER updated_at;
