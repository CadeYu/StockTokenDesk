CREATE TABLE pool_activity_recent_checkpoint (
    chain_id INT NOT NULL,
    protocol VARCHAR(8) CHARACTER SET ascii NOT NULL,
    pool_id VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    last_scanned_block BIGINT NOT NULL,
    last_scanned_block_hash CHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    last_scanned_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (chain_id, protocol, pool_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
