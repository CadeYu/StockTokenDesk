CREATE TABLE financial_presentation_policy (
    chain_id INT NOT NULL,
    contract_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    display_status VARCHAR(48) CHARACTER SET ascii NOT NULL,
    title VARCHAR(255) NOT NULL,
    reason VARCHAR(2048) NOT NULL,
    source_name VARCHAR(128) CHARACTER SET ascii NOT NULL,
    source_url VARCHAR(512) NULL,
    observed_at TIMESTAMP(6) NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (chain_id, contract_address),
    CHECK (chain_id > 0),
    CHECK (display_status IN ('NOT_YET_AVAILABLE', 'SOURCE_UNSUPPORTED', 'FUND_PROFILE_REVIEW_REQUIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO financial_presentation_policy
(chain_id, contract_address, display_status, title, reason, source_name, source_url, observed_at)
VALUES
(4663, '0xbbb6c29bcc3a1028a2b54310df73f4f7a3bcb373', 'NOT_YET_AVAILABLE',
 'Operating metrics are not available yet',
 'No confirmed quarterly or annual operating metrics are available from the current SEC data source.',
 'SEC Company Facts', 'https://data.sec.gov/api/xbrl/companyfacts/CIK0002130357.json', '2026-12-22 00:00:00'),
(4663, '0x84cab63bc87912e71ad199ff14a0ba45de68fef8', 'SOURCE_UNSUPPORTED',
 'Operating metrics are not mapped from this source',
 'The current SEC record does not contain confirmed operating facts that can be mapped to the StockTokenDesk financial metric model.',
 'SEC Company Facts', 'https://data.sec.gov/api/xbrl/companyfacts/CIK0002120882.json', '2026-12-22 00:00:00'),
(4663, '0x117cc2133c37b721f49de2a7a74833232b3b4c0c', 'FUND_PROFILE_REVIEW_REQUIRED',
 'Fund identity pending',
 'This asset appears to represent a fund, but its fund identity is not approved for homepage publication.',
 'SEC Company Facts', 'https://data.sec.gov/api/xbrl/companyfacts/CIK0000884394.json', '2026-12-22 00:00:00');
