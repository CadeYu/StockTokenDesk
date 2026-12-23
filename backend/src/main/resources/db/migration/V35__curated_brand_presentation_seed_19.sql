-- Corning Incorporated Logo.svg, Commons SHA-1: 96a8fce3789dde494dd89bb78335800324ed63f8.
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
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-23-wikimedia-batch-19'
FROM (
    SELECT 'GLW' AS ticker, '0x7c04e6a3368f2a1de3874f0e80d2e0a1a9915da6' AS contract_address,
           '0000024741' AS cik, '/assets/brands/corning.svg' AS logo_src, 'corning-blue' AS theme_id,
           '#005ed1' AS accent, 'Corning is shown with the wordmark from its 2009 annual report.' AS summary,
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1117296162' AS source_url
) brand
JOIN catalog_snapshot_entry e ON e.chain_id = 4663 AND e.contract_address = brand.contract_address
    AND e.ticker = brand.ticker AND e.snapshot_id = (SELECT MAX(id) FROM catalog_snapshot)
JOIN security_master sm ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
    AND sm.cik = brand.cik AND sm.quality_status = 'VERIFIED'
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
