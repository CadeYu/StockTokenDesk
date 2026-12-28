CREATE TABLE pool_swap_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    chain_id INT NOT NULL,
    protocol VARCHAR(8) CHARACTER SET ascii NOT NULL,
    pool_id VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    token_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    transaction_hash CHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    log_index INT NOT NULL,
    block_number BIGINT NOT NULL,
    block_hash CHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    observed_at TIMESTAMP(6) NOT NULL,
    settlement_amount_raw VARCHAR(100) CHARACTER SET ascii NOT NULL,
    token0_amount_raw VARCHAR(100) CHARACTER SET ascii NULL,
    token1_amount_raw VARCHAR(100) CHARACTER SET ascii NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_pool_swap_event_identity (chain_id, protocol, pool_id, transaction_hash, log_index),
    KEY ix_pool_swap_event_window (chain_id, token_address, observed_at, block_number),
    KEY ix_pool_swap_event_pool (chain_id, protocol, pool_id, block_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE pool_activity_checkpoint (
    chain_id INT NOT NULL,
    protocol VARCHAR(8) CHARACTER SET ascii NOT NULL,
    pool_id VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    last_scanned_block BIGINT NOT NULL,
    last_scanned_block_hash CHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (chain_id, protocol, pool_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE pool_activity_sync_job (
    id BIGINT NOT NULL AUTO_INCREMENT,
    chain_id INT NOT NULL,
    protocol VARCHAR(8) CHARACTER SET ascii NOT NULL,
    pool_id VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    token_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    settlement_token_is_token0 BOOLEAN NOT NULL,
    job_type VARCHAR(16) CHARACTER SET ascii NOT NULL,
    window_start TIMESTAMP(6) NOT NULL,
    window_end TIMESTAMP(6) NOT NULL,
    from_block BIGINT NOT NULL,
    to_block BIGINT NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    lease_owner VARCHAR(128) CHARACTER SET ascii NULL,
    lease_until TIMESTAMP(6) NULL,
    last_error TEXT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_pool_activity_sync_job_window (chain_id, protocol, pool_id, job_type, window_start, window_end, from_block, to_block),
    KEY ix_pool_activity_sync_job_claim (status, next_attempt_at, lease_until)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
