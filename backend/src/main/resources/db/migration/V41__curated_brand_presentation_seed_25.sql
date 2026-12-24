-- Cerebras logo.svg, Commons revision 1199050813, SHA-1: 1b898b4bb3732359219462e213236a61f1bd877d.
-- Constellation Logo 2012.svg, Commons revision 1132264121, SHA-1: 45fdacc4e7df7ec70b6cfaeaa015fc7bbd5b57ca.
-- Comfort Systems USA logo.svg, Commons revision 1130639601, SHA-1: 1f6c8d17394412bdc6f4f7338ac5a19920311676.
-- Trump Media & Technology Group logo.svg, Commons revision 1058539956, SHA-1: 04fa71bac072a44b5aee958e3b6db383ce51c9ad.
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
       'VERIFIED', 'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN', brand.source_url,
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-23-wikimedia-batch-25'
FROM (
    SELECT 'CBRS' AS ticker, '0x5c90450bbb4273d7b2f17cf6917aeb237a569679' AS contract_address,
           '0002021728' AS cik, '/assets/brands/cerebras.svg' AS logo_src, 'cerebras-blue' AS theme_id,
           '#1166a8' AS accent, 'Cerebras Systems is shown with its public-domain wordmark.' AS summary,
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1199050813' AS source_url
    UNION ALL
    SELECT 'CEG', '0xae517a2903e68bd929dfd15be875f8369d53e94a', '0001868275',
           '/assets/brands/constellation-energy.svg', 'constellation-blue', '#0868a8',
           'Constellation Energy is shown with its 2012 public-domain wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1132264121'
    UNION ALL
    SELECT 'DJT', '0x1d11f0496982706c5e14a514d4e79f2e6bde4516', '0001849635',
           '/assets/brands/trump-media.svg', 'trump-media-blue', '#163e70',
           'Trump Media & Technology Group is shown with its public-domain wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1058539956'
    UNION ALL
    SELECT 'FIX', '0x93dbb1d2dc5d63f4abacff30485273f538df68ac', '0001035983',
           '/assets/brands/comfort-systems.svg', 'comfort-systems-blue', '#0d6b91',
           'Comfort Systems USA is shown with its public-domain wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1130639601'
) brand
JOIN catalog_snapshot_entry e ON e.chain_id = 4663 AND e.contract_address = brand.contract_address
    AND e.ticker = brand.ticker AND e.snapshot_id = (SELECT MAX(id) FROM catalog_snapshot)
JOIN security_master sm ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
    AND sm.cik = brand.cik AND sm.quality_status = 'VERIFIED'
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
