-- Icons are generated from simple-icons 16.41.0 package paths, licensed CC0.
-- Simple Icons does not grant issuer trademark rights; this is source and asset provenance only.
INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id, e.contract_address, e.ticker, sm.legal_name,
       COALESCE(p.exchange_name, 'Exchange unavailable'), COALESCE(p.sector, 'Asset context pending'),
       brand.summary, 'GENERIC_MARKET', brand.logo_src,
       JSON_OBJECT('id', brand.theme_id, 'primaryColor', '#142a40', 'accentColor', brand.accent,
                   'backgroundColor', '#f1f6fa', 'panelColor', '#ffffff', 'borderColor', '#8294a4',
                   'textColor', '#162838', 'mutedColor', '#43596a', 'contrastMode', 'LIGHT'),
       'Latest filing summary is connected separately through SEC Company Facts', CURRENT_TIMESTAMP(6),
       'VERIFIED', 'SIMPLE_ICONS_CC0', brand.source_url,
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-24-simple-icons-16.41.0'
FROM (
    SELECT 'AMD' AS ticker, '0x86923f96303d656e4aa86d9d42d1e57ad2023fdc' AS contract_address,
           '0000002488' AS cik, '/assets/brands/amd.svg' AS logo_src, 'amd-red' AS theme_id, '#ed1c24' AS accent,
           'AMD is shown with the Simple Icons AMD mark.' AS summary,
           'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/amd.svg' AS source_url
    UNION ALL SELECT 'AVGO', '0x156e175dd063a8ce274c50654ef40e0032b3fbcf', '0001730168', '/assets/brands/broadcom.svg', 'broadcom-red', '#c8102e', 'Broadcom is shown with the Simple Icons Broadcom mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/broadcom.svg'
    UNION ALL SELECT 'BB', '0x48e39e56acdba37b09020c0b734a613c9a2f100a', '0001070235', '/assets/brands/blackberry.svg', 'blackberry-black', '#111111', 'BlackBerry is shown with the Simple Icons Blackberry mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/blackberry.svg'
    UNION ALL SELECT 'NET', '0x116f00968269b7bfbad4109ce591d6e74c0601d4', '0001477333', '/assets/brands/cloudflare.svg', 'cloudflare-orange', '#f38020', 'Cloudflare is shown with the Simple Icons Cloudflare mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/cloudflare.svg'
    UNION ALL SELECT 'DELL', '0x941ae714ec6d8130c7b75d67160ca08f1e7d11dd', '0001571996', '/assets/brands/dell.svg', 'dell-blue', '#007db8', 'Dell Technologies is shown with the Simple Icons Dell mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/dell.svg'
    UNION ALL SELECT 'F', '0x25c288e6d899b9bc30160965ad9644c67e73be0c', '0000037996', '/assets/brands/ford.svg', 'ford-blue', '#00274e', 'Ford is shown with the Simple Icons Ford mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/ford.svg'
    UNION ALL SELECT 'GOOGL', '0x2e0847e8910a9732eb3fb1bb4b70a580adad4fe3', '0001652044', '/assets/brands/google.svg', 'google-blue', '#4285f4', 'Alphabet is shown with the Simple Icons Google mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/google.svg'
    UNION ALL SELECT 'INTC', '0xc72b96e0e48ecd4dc75e1e45396e26300bc39681', '0000050863', '/assets/brands/intel.svg', 'intel-blue', '#0071c5', 'Intel is shown with the Simple Icons Intel mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/intel.svg'
    UNION ALL SELECT 'INTU', '0x56d23bee5f41a7120170b0c603dae30128e460e9', '0000896878', '/assets/brands/intuit.svg', 'intuit-blue', '#236cff', 'Intuit is shown with the Simple Icons Intuit mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/intuit.svg'
    UNION ALL SELECT 'MDB', '0xddf2266b79abf0b48898959b0ed6e6adf512be74', '0001441816', '/assets/brands/mongodb.svg', 'mongodb-green', '#47a248', 'MongoDB is shown with the Simple Icons MongoDB mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/mongodb.svg'
    UNION ALL SELECT 'PLTR', '0x894e1ec2d74ffe5aef8dc8a9e84686accb964f2a', '0001321655', '/assets/brands/palantir.svg', 'palantir-black', '#101113', 'Palantir is shown with the Simple Icons Palantir mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/palantir.svg'
    UNION ALL SELECT 'RDDT', '0x05b37fb53a299a1b874a619e1c4c404d52c36f4c', '0001713445', '/assets/brands/reddit.svg', 'reddit-orange', '#ff4500', 'Reddit is shown with the Simple Icons Reddit mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/reddit.svg'
    UNION ALL SELECT 'SHOP', '0xf53f66751b1eff985311b693531e3290f600c410', '0001594805', '/assets/brands/shopify.svg', 'shopify-green', '#7ab55c', 'Shopify is shown with the Simple Icons Shopify mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/shopify.svg'
    UNION ALL SELECT 'SPCX', '0x4a0e65a3eccec6dbe60ae065f2e7bb85fae35eea', '0001181412', '/assets/brands/spacex.svg', 'spacex-black', '#000000', 'SpaceX is shown with the Simple Icons SpaceX mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/spacex.svg'
    UNION ALL SELECT 'TSLA', '0x322f0929c4625ed5bad873c95208d54e1c003b2d', '0001318605', '/assets/brands/tesla.svg', 'tesla-red', '#cc0000', 'Tesla is shown with the Simple Icons Tesla mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/tesla.svg'
    UNION ALL SELECT 'UPS', '0xf23250dac154d05bb671cb0d0ebef3c635c79ce2', '0001090727', '/assets/brands/ups.svg', 'ups-brown', '#150400', 'UPS is shown with the Simple Icons UPS mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/ups.svg'
    UNION ALL SELECT 'V', '0x9bff87700337babf5099e99f322f888dafb1d551', '0001403161', '/assets/brands/visa.svg', 'visa-blue', '#1a1f71', 'Visa is shown with the Simple Icons Visa mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/visa.svg'
    UNION ALL SELECT 'ZM', '0x44c4f142009036cf477ed2d09932051843137cf1', '0001585521', '/assets/brands/zoom.svg', 'zoom-blue', '#0b5cff', 'Zoom is shown with the Simple Icons Zoom mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/zoom.svg'
    UNION ALL SELECT 'NVDA', '0xd0601ce157db5bdc3162bbac2a2c8af5320d9eec', '0001045810', '/assets/brands/nvidia.svg', 'nvidia-green', '#76b900', 'NVIDIA is shown with the Simple Icons NVIDIA mark.', 'https://github.com/simple-icons/simple-icons/blob/16.41.0/icons/nvidia.svg'
) brand
JOIN catalog_snapshot_entry e ON e.chain_id = 4663 AND e.contract_address = brand.contract_address
    AND e.ticker = brand.ticker AND e.snapshot_id = (SELECT MAX(id) FROM catalog_snapshot)
JOIN security_master sm ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
    AND sm.cik = brand.cik AND sm.quality_status = 'VERIFIED'
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
