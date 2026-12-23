-- Cognizant logo 2022.svg, Commons SHA-1: fd455447f53da971734602aeacb3edd7766d5fe2.
-- KLA Corp. logo.svg, Commons SHA-1: df4f1a24a70ee6004fc71650a367eafbeeb9787f.
-- Moderna logo.svg, Commons SHA-1: 208ca139ab7f6650affa836edcc4b2b058a72dd6.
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
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-23-wikimedia-batch-20'
FROM (
    SELECT 'CTSH' AS ticker, '0x63d5a3b6939a33f1e75d8bcd85759858239600db' AS contract_address,
           '0001058290' AS cik, '/assets/brands/cognizant.svg' AS logo_src, 'cognizant-blue' AS theme_id,
           '#000048' AS accent, 'Cognizant is shown with its 2022 wordmark.' AS summary,
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1251610579' AS source_url
    UNION ALL
    SELECT 'KLAC', '0x96b933c74ecb4a0926b9210cef7b743ef46be2e9',
           '0000319201', '/assets/brands/kla.svg', 'kla-violet',
           '#41007f', 'KLA is shown with its purple and blue corporate logo.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1114787228'
    UNION ALL
    SELECT 'MRNA', '0x43b07d15ce533bec5476d70c22a78a1b2b662155',
           '0001682852', '/assets/brands/moderna.svg', 'moderna-red',
           '#e51937', 'Moderna is shown with its red wordmark and blue underline.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1223487769'
) brand
JOIN catalog_snapshot_entry e ON e.chain_id = 4663 AND e.contract_address = brand.contract_address
    AND e.ticker = brand.ticker AND e.snapshot_id = (SELECT MAX(id) FROM catalog_snapshot)
JOIN security_master sm ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
    AND sm.cik = brand.cik AND sm.quality_status = 'VERIFIED'
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
