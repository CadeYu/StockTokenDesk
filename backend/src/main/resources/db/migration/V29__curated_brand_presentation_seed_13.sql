INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id,
       e.contract_address,
       e.ticker,
       COALESCE(p.display_name, p.legal_name, e.ticker),
       COALESCE(p.exchange_name, 'Exchange unavailable'),
       COALESCE(p.sector, 'Asset context pending'),
       CASE e.ticker
           WHEN 'BE' THEN 'Bloom Energy is presented with its public wordmark; the underlying security identity remains Bloom Energy Corporation.'
           WHEN 'HPE' THEN 'Hewlett Packard Enterprise is presented with its public wordmark; the underlying security identity remains Hewlett Packard Enterprise Company.'
           WHEN 'LRCX' THEN 'Lam Research is presented with its public wordmark; the underlying security identity remains Lam Research Corporation.'
       END,
       CASE e.ticker
           WHEN 'BE' THEN 'BLOOM_CLEAN_ENERGY'
           WHEN 'HPE' THEN 'HPE_ENTERPRISE_TECHNOLOGY'
           WHEN 'LRCX' THEN 'LAM_RESEARCH_SEMICONDUCTOR'
       END,
       CASE e.ticker
           WHEN 'BE' THEN '/assets/brands/bloomenergy.svg'
           WHEN 'HPE' THEN '/assets/brands/hpe.svg'
           WHEN 'LRCX' THEN '/assets/brands/lamresearch.svg'
       END,
       CASE e.ticker
           WHEN 'BE' THEN JSON_OBJECT('id','bloom-green','primaryColor','#f0fff7','accentColor','#43b02a','backgroundColor','#0a2518','panelColor','rgba(15, 73, 47, 0.86)','borderColor','rgba(67, 176, 42, 0.30)','textColor','#f0fff7','mutedColor','#acd7bc','contrastMode','DARK')
           WHEN 'HPE' THEN JSON_OBJECT('id','hpe-green','primaryColor','#f0fff7','accentColor','#01a982','backgroundColor','#06251f','panelColor','rgba(8, 74, 61, 0.86)','borderColor','rgba(1, 169, 130, 0.30)','textColor','#f0fff7','mutedColor','#abd7cc','contrastMode','DARK')
           WHEN 'LRCX' THEN JSON_OBJECT('id','lam-orange','primaryColor','#fff8f1','accentColor','#f58220','backgroundColor','#2a1609','panelColor','rgba(89, 44, 14, 0.86)','borderColor','rgba(245, 130, 32, 0.30)','textColor','#fff8f1','mutedColor','#dfb99e','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       CASE e.ticker
           WHEN 'BE' THEN 'https://commons.wikimedia.org/wiki/File:Bloom_Energy_logo.svg'
           WHEN 'HPE' THEN 'https://commons.wikimedia.org/wiki/File:Hewlett_Packard_Enterprise_logo.svg'
           WHEN 'LRCX' THEN 'https://commons.wikimedia.org/wiki/File:Lam_Research_logo.svg'
       END,
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23-wikimedia-batch-8'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('BE','HPE','LRCX')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
