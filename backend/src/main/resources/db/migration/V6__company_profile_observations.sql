CREATE TABLE company_profile_observation (
    chain_id INT NOT NULL,
    contract_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    display_name VARCHAR(255) NULL,
    legal_name VARCHAR(255) NULL,
    ticker VARCHAR(32) CHARACTER SET ascii NOT NULL,
    exchange_name VARCHAR(64) NULL,
    sector VARCHAR(128) NULL,
    industry VARCHAR(128) NULL,
    website_url VARCHAR(512) NULL,
    source_name VARCHAR(128) CHARACTER SET ascii NOT NULL,
    source_url VARCHAR(512) NULL,
    observed_at TIMESTAMP(6) NULL,
    quality_status VARCHAR(32) CHARACTER SET ascii NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (chain_id, contract_address),
    CHECK (chain_id > 0),
    CHECK (quality_status IN ('CURATED', 'VERIFIED', 'UNAVAILABLE')),
    CHECK (display_name IS NOT NULL OR quality_status = 'UNAVAILABLE')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO company_profile_observation
(chain_id, contract_address, display_name, legal_name, ticker, exchange_name, sector, industry,
 website_url, source_name, source_url, observed_at, quality_status)
VALUES
(4663, '0xaf3d76f1834a1d425780943c99ea8a608f8a93f9', 'Apple', 'Apple Inc.', 'AAPL', 'NASDAQ',
 'Consumer technology', 'Technology hardware, software and services', NULL, 'PROJECT_CURATED', NULL,
 '2026-12-21 00:00:00', 'CURATED'),
(4663, '0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8', 'Roblox', 'Roblox Corporation', 'RBLX', 'NYSE',
 'Interactive entertainment', 'Online entertainment platform', NULL, 'PROJECT_CURATED', NULL,
 '2026-12-21 00:00:00', 'CURATED'),
(4663, '0x5e81213613b6b86eab4c6c50d718d34359459786', 'Take-Two Interactive', 'Take-Two Interactive Software, Inc.', 'TTWO', 'NASDAQ',
 'Interactive entertainment', 'Video game publishing', NULL, 'PROJECT_CURATED', NULL,
 '2026-12-21 00:00:00', 'CURATED');
