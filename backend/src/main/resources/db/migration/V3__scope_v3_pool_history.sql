CREATE TABLE v3_pool_block (
    chain_id INT NOT NULL,
    pool_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    height BIGINT NOT NULL,
    block_hash VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    parent_hash VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    PRIMARY KEY (chain_id, pool_address, height),
    UNIQUE (chain_id, pool_address, block_hash),
    CHECK (height >= 0)
) ENGINE=InnoDB;

CREATE TABLE v3_pool_swap (
    chain_id INT NOT NULL,
    pool_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    height BIGINT NOT NULL,
    log_index INT NOT NULL,
    transaction_hash VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    raw_log LONGTEXT CHARACTER SET utf8mb4 NOT NULL,
    amount0 VARCHAR(79) CHARACTER SET ascii NOT NULL,
    amount1 VARCHAR(79) CHARACTER SET ascii NOT NULL,
    PRIMARY KEY (chain_id, pool_address, height, log_index),
    FOREIGN KEY (chain_id, pool_address, height) REFERENCES v3_pool_block(chain_id, pool_address, height) ON DELETE CASCADE,
    CHECK (log_index >= 0)
) ENGINE=InnoDB;

CREATE TABLE v3_pool_reconciliation (
    chain_id INT NOT NULL,
    pool_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    pending BOOLEAN NOT NULL,
    PRIMARY KEY (chain_id, pool_address)
) ENGINE=InnoDB;

-- V2 stored only the RBLX/USDG pool. Stop V2 writers before upgrading.
START TRANSACTION;
INSERT INTO v3_pool_block (chain_id, pool_address, height, block_hash, parent_hash)
SELECT 4663, '0x2ef5945cd5664876b6481fdacfaa2942995a4da8', height, block_hash, parent_hash FROM pool_block;
INSERT INTO v3_pool_swap (chain_id, pool_address, height, log_index, transaction_hash, raw_log, amount0, amount1)
SELECT 4663, '0x2ef5945cd5664876b6481fdacfaa2942995a4da8', height, log_index, transaction_hash, raw_log, amount0, amount1 FROM pool_swap;
INSERT INTO v3_pool_reconciliation (chain_id, pool_address, pending)
SELECT 4663, '0x2ef5945cd5664876b6481fdacfaa2942995a4da8', pending FROM pool_reconciliation;
COMMIT;
