CREATE TABLE catalog_snapshot (
    id BIGINT NOT NULL AUTO_INCREMENT,
    source VARCHAR(64) NOT NULL DEFAULT 'rhj-address-reconciliation-v1',
    observed_date DATE NOT NULL,
    imported_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    fingerprint BINARY(32) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_catalog_snapshot_fingerprint (fingerprint)
) ENGINE=InnoDB;

CREATE TABLE catalog_snapshot_entry (
    snapshot_id BIGINT NOT NULL,
    entry_index INT NOT NULL,
    chain_id INT NOT NULL,
    contract_address VARCHAR(42) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    rhj_uid VARCHAR(66) CHARACTER SET ascii NOT NULL,
    ticker TEXT NOT NULL,
    token_name TEXT NOT NULL,
    PRIMARY KEY (snapshot_id, entry_index),
    UNIQUE KEY uq_catalog_snapshot_token (snapshot_id, chain_id, contract_address),
    FOREIGN KEY (snapshot_id) REFERENCES catalog_snapshot (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
