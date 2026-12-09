CREATE TABLE pool_block (
    height BIGINT NOT NULL PRIMARY KEY,
    block_hash VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    parent_hash VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    CHECK (height >= 0)
) ENGINE=InnoDB;

CREATE TABLE pool_swap (
    height BIGINT NOT NULL,
    log_index INT NOT NULL,
    transaction_hash VARCHAR(66) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    raw_log LONGTEXT CHARACTER SET utf8mb4 NOT NULL,
    amount0 VARCHAR(79) CHARACTER SET ascii NOT NULL,
    amount1 VARCHAR(79) CHARACTER SET ascii NOT NULL,
    PRIMARY KEY (height, log_index),
    FOREIGN KEY (height) REFERENCES pool_block(height) ON DELETE CASCADE,
    CHECK (log_index >= 0)
) ENGINE=InnoDB;

CREATE TABLE pool_reconciliation (
    singleton TINYINT NOT NULL PRIMARY KEY CHECK (singleton = 1),
    pending BOOLEAN NOT NULL
) ENGINE=InnoDB;

INSERT INTO pool_reconciliation (singleton, pending) VALUES (1, FALSE);
