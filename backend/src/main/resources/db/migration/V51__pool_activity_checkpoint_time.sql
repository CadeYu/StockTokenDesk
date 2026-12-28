ALTER TABLE pool_activity_checkpoint
    ADD COLUMN last_scanned_at TIMESTAMP(6) NOT NULL DEFAULT '1970-01-02 00:00:00.000000' AFTER last_scanned_block_hash;
