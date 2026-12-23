CREATE TABLE asset_presentation (
    chain_id INT NOT NULL,
    contract_address CHAR(42) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    ticker VARCHAR(32) CHARACTER SET ascii NOT NULL,
    company_name VARCHAR(255) NOT NULL,
    exchange_name VARCHAR(64) NOT NULL,
    sector VARCHAR(128) NOT NULL,
    summary TEXT NOT NULL,
    motif VARCHAR(64) CHARACTER SET ascii NOT NULL,
    logo_src VARCHAR(512) NULL,
    theme_json JSON NOT NULL,
    filing_label VARCHAR(255) NOT NULL,
    observed_at TIMESTAMP(6) NULL,
    quality_status VARCHAR(32) CHARACTER SET ascii NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (chain_id, contract_address),
    CHECK (chain_id > 0),
    CHECK (quality_status IN ('VERIFIED', 'FALLBACK'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json, filing_label, observed_at, quality_status)
VALUES
(4663, '0xaf3d76f1834a1d425780943c99ea8a608f8a93f9', 'AAPL', 'Apple Inc.', 'NASDAQ: AAPL', 'Consumer technology',
 'A consumer technology business spanning personal devices, software, and services.', 'APPLE_DEVICES', '/assets/apple-logo-white.svg',
 JSON_OBJECT('id','apple-graphite','primaryColor','#f5f7fa','accentColor','#a9f0d0','backgroundColor','#0e1319','panelColor','rgba(20, 27, 35, 0.84)','borderColor','rgba(169, 240, 208, 0.25)','textColor','#f5f7fa','mutedColor','#aeb9c4','contrastMode','DARK'),
 'Latest filing summary is not connected', '2026-12-21 00:00:00', 'VERIFIED'),
(4663, '0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8', 'RBLX', 'Roblox Corporation', 'NYSE: RBLX', 'Interactive entertainment',
 'A user-generated immersive platform where communities build, play, and socialize.', 'ROBLOX_WORLDS', NULL,
 JSON_OBJECT('id','roblox-electric','primaryColor','#ffffff','accentColor','#5ee7ff','backgroundColor','#071526','panelColor','rgba(8, 27, 49, 0.86)','borderColor','rgba(94, 231, 255, 0.28)','textColor','#f4fbff','mutedColor','#9ab7ca','contrastMode','DARK'),
 'Latest filing summary is not connected', '2026-12-21 00:00:00', 'VERIFIED'),
(4663, '0x5e81213613b6b86eab4c6c50d718d34359459786', 'TTWO', 'Take-Two Interactive Software, Inc.', 'NASDAQ: TTWO', 'Interactive entertainment',
 'An interactive entertainment publisher known for globally recognized game franchises.', 'TAKE_TWO_STUDIOS', NULL,
 JSON_OBJECT('id','take-two-studio','primaryColor','#fff4ed','accentColor','#ff8b5c','backgroundColor','#1a1111','panelColor','rgba(42, 23, 22, 0.86)','borderColor','rgba(255, 139, 92, 0.28)','textColor','#fff6f0','mutedColor','#c9a9a0','contrastMode','DARK'),
 'Latest filing summary is not connected', '2026-12-21 00:00:00', 'VERIFIED');
