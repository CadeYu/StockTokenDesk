-- Legacy headers contain no timestamp evidence.
ALTER TABLE v3_pool_block
    ADD COLUMN block_timestamp BIGINT NULL,
    ADD INDEX ix_pool_block_time (chain_id, pool_address, block_timestamp, height);
