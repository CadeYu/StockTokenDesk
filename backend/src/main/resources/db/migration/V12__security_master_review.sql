CREATE TABLE security_master_review (
    chain_id INT NOT NULL,
    contract_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    ticker VARCHAR(32) CHARACTER SET ascii NOT NULL,
    token_name VARCHAR(255) NOT NULL,
    candidate_status VARCHAR(32) CHARACTER SET ascii NOT NULL,
    candidate_cik CHAR(10) CHARACTER SET ascii NULL,
    candidate_legal_name VARCHAR(255) NULL,
    security_type VARCHAR(32) CHARACTER SET ascii NULL,
    cik CHAR(10) CHARACTER SET ascii NULL,
    legal_name VARCHAR(255) NULL,
    display_name VARCHAR(255) NULL,
    exchange_name VARCHAR(64) NULL,
    sector VARCHAR(128) NULL,
    industry VARCHAR(128) NULL,
    website_url VARCHAR(512) NULL,
    source_set_json JSON NOT NULL,
    review_status VARCHAR(32) CHARACTER SET ascii NOT NULL,
    reviewer VARCHAR(255) NULL,
    reason VARCHAR(2048) NULL,
    reviewed_at TIMESTAMP(6) NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (chain_id, contract_address),
    KEY idx_security_master_review_status (review_status, chain_id, contract_address),
    CHECK (chain_id > 0),
    CHECK (candidate_status IN ('VERIFIED', 'REVIEW_REQUIRED', 'UNAVAILABLE')),
    CHECK (review_status IN ('PENDING', 'APPROVED', 'REJECTED', 'RETIRED')),
    CHECK (security_type IS NULL OR security_type IN ('EQUITY', 'ETF', 'OTHER')),
    CHECK (cik IS NULL OR cik REGEXP '^[0-9]{10}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE security_master_review_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    chain_id INT NOT NULL,
    contract_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    previous_status VARCHAR(32) CHARACTER SET ascii NULL,
    next_status VARCHAR(32) CHARACTER SET ascii NOT NULL,
    reviewer VARCHAR(255) NOT NULL,
    reason VARCHAR(2048) NOT NULL,
    occurred_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_security_master_review_event_asset (chain_id, contract_address, occurred_at, id),
    CONSTRAINT fk_security_master_review_event_review
        FOREIGN KEY (chain_id, contract_address)
        REFERENCES security_master_review (chain_id, contract_address),
    CHECK (next_status IN ('PENDING', 'APPROVED', 'REJECTED', 'RETIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
