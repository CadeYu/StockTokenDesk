-- Pin the Commons description revisions so the review remains traceable if a file is replaced.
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
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-23-wikimedia-batch-18'
FROM (
    SELECT 'JBL' AS ticker, '0xeaf2512dfc1beac608f8794b3793cd4e02894aa6' AS contract_address,
           '0000898293' AS cik, '/assets/brands/jabil.svg' AS logo_src, 'jabil-blue' AS theme_id,
           '#0d4d84' AS accent, 'Jabil is shown with its Jabil Circuit wordmark.' AS summary,
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1257392604' AS source_url
    UNION ALL
    SELECT 'TER', '0x2778c5024d5ca2cdb0f8ead671ffc69963adcd9c', '0000097210',
           '/assets/brands/teradyne.svg', 'teradyne-blue', '#215299',
           'Teradyne is shown with its blue wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1117825862'
) brand
JOIN catalog_snapshot_entry e ON e.chain_id = 4663 AND e.contract_address = brand.contract_address
    AND e.ticker = brand.ticker AND e.snapshot_id = (SELECT MAX(id) FROM catalog_snapshot)
JOIN security_master sm ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
    AND sm.cik = brand.cik AND sm.quality_status = 'VERIFIED'
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
