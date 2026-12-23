CREATE TABLE security_fund_identity (
    chain_id INT NOT NULL,
    contract_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    ticker VARCHAR(32) CHARACTER SET ascii NOT NULL,
    registrant_cik CHAR(10) CHARACTER SET ascii NOT NULL,
    series_id VARCHAR(32) CHARACTER SET ascii NOT NULL,
    class_id VARCHAR(32) CHARACTER SET ascii NOT NULL,
    source_name VARCHAR(128) CHARACTER SET ascii NOT NULL,
    source_url VARCHAR(512) NOT NULL,
    observed_at TIMESTAMP(6) NOT NULL,
    quality_status VARCHAR(32) CHARACTER SET ascii NOT NULL,
    reason VARCHAR(512) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (chain_id, contract_address),
    KEY idx_security_fund_identity_ticker (ticker),
    CHECK (chain_id > 0),
    CHECK (registrant_cik REGEXP '^[0-9]{10}$'),
    CHECK (quality_status IN ('VERIFIED', 'REVIEW_REQUIRED', 'UNAVAILABLE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
