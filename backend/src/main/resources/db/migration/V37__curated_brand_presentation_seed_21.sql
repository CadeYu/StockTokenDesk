-- Arista-networks-logo.svg, Commons SHA-1: 2e4ccb0e31cc78e485e40dda2781610aa92a4bf9.
-- JNJ Logo New.svg, Commons SHA-1: f77e7a079237c4f48f887c227c9d94c4dcd9d1f9.
-- Kohl's logo.svg, Commons SHA-1: f9a51e39cc677824b65e44ab51073ed2a90c8659.
INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id, e.contract_address, e.ticker, sm.legal_name,
       COALESCE(p.exchange_name, 'Exchange unavailable'), COALESCE(p.sector, 'Asset context pending'),
       brand.summary, 'GENERIC_MARKET', brand.logo_src,
       JSON_OBJECT('id', brand.theme_id, 'primaryColor', '#142a40', 'accentColor', brand.accent,
                   'backgroundColor', '#f1f6fa', 'panelColor', '#ffffff', 'borderColor', '#8294a4',
                   'textColor', '#162838', 'mutedColor', '#43596a', 'contrastMode', 'LIGHT'),
       'Latest filing summary is connected separately through SEC Company Facts',
       CURRENT_TIMESTAMP(6), 'VERIFIED', 'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN', brand.source_url,
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-23-wikimedia-batch-21'
FROM (
    SELECT 'ANET' AS ticker, '0x28babd556b60e53663b8615036479a29c2cdd1bf' AS contract_address,
           '0001596532' AS cik, '/assets/brands/arista-networks.svg' AS logo_src, 'arista-blue' AS theme_id,
           '#16325B' AS accent, 'Arista Networks is shown with its corporate logo.' AS summary,
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1153343015' AS source_url
    UNION ALL
    SELECT 'JNJ', '0x03dfbbe0ac4e7bcdafd08ed41a400326b77d8c80',
           '0000200406', '/assets/brands/johnson-and-johnson.svg', 'jnj-red',
           '#bd1600', 'Johnson & Johnson is shown with its 2023 wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1252406243'
    UNION ALL
    SELECT 'KSS', '0x12e3c047bf9aecaf9ddc98c05c31bfd1dd043993',
           '0000885639', '/assets/brands/kohls.svg', 'kohls-maroon',
           '#800033', 'Kohl''s is shown with its maroon wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1302272409'
) brand
JOIN catalog_snapshot_entry e ON e.chain_id = 4663 AND e.contract_address = brand.contract_address
    AND e.ticker = brand.ticker AND e.snapshot_id = (SELECT MAX(id) FROM catalog_snapshot)
JOIN security_master sm ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
    AND sm.cik = brand.cik AND sm.quality_status = 'VERIFIED'
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
