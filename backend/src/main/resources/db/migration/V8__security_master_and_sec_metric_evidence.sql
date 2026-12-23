ALTER TABLE financial_metric_observation
    ADD COLUMN source_type VARCHAR(16) CHARACTER SET ascii NOT NULL DEFAULT 'REPORTED' AFTER source_name,
    ADD COLUMN raw_fact_name VARCHAR(128) CHARACTER SET ascii NULL AFTER source_type,
    ADD COLUMN accession_number VARCHAR(32) CHARACTER SET ascii NULL AFTER raw_fact_name,
    ADD CONSTRAINT financial_metric_observation_source_type_check
        CHECK (source_type IN ('REPORTED', 'DERIVED'));

CREATE TABLE security_master (
    chain_id INT NOT NULL,
    contract_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    cik CHAR(10) CHARACTER SET ascii NOT NULL,
    legal_name VARCHAR(255) NOT NULL,
    source_name VARCHAR(128) CHARACTER SET ascii NOT NULL,
    source_url VARCHAR(512) NULL,
    observed_at TIMESTAMP(6) NULL,
    quality_status VARCHAR(32) CHARACTER SET ascii NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (chain_id, contract_address),
    CHECK (chain_id > 0),
    CHECK (cik REGEXP '^[0-9]{10}$'),
    CHECK (quality_status IN ('VERIFIED', 'REVIEW_REQUIRED', 'UNAVAILABLE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO security_master
(chain_id, contract_address, cik, legal_name, source_name, source_url, observed_at, quality_status)
VALUES
(4663, '0xaf3d76f1834a1d425780943c99ea8a608f8a93f9', '0000320193', 'Apple Inc.',
 'SEC_COMPANY_FACTS_MAPPING', 'https://data.sec.gov/api/xbrl/companyfacts/CIK0000320193.json',
 '2026-12-21 00:00:00', 'VERIFIED'),
(4663, '0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8', '0001315098', 'Roblox Corporation',
 'SEC_COMPANY_FACTS_MAPPING', 'https://data.sec.gov/api/xbrl/companyfacts/CIK0001315098.json',
 '2026-12-21 00:00:00', 'VERIFIED'),
(4663, '0x5e81213613b6b86eab4c6c50d718d34359459786', '0000946581', 'Take-Two Interactive Software, Inc.',
 'SEC_COMPANY_FACTS_MAPPING', 'https://data.sec.gov/api/xbrl/companyfacts/CIK0000946581.json',
 '2026-12-21 00:00:00', 'VERIFIED');
