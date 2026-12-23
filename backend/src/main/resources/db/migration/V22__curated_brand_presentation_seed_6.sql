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
           WHEN 'IBM' THEN 'IBM is presented with its public IBM wordmark while the underlying security identity remains International Business Machines Corporation.'
           WHEN 'MSFT' THEN 'Microsoft is presented with its public four-color window mark while the underlying security identity remains Microsoft Corporation.'
       END,
       CASE e.ticker
           WHEN 'IBM' THEN 'IBM_ENTERPRISE_SYSTEMS'
           WHEN 'MSFT' THEN 'MICROSOFT_WINDOWS'
       END,
       CASE e.ticker
           WHEN 'IBM' THEN '/assets/brands/ibm.svg'
           WHEN 'MSFT' THEN '/assets/brands/microsoft.svg'
       END,
       CASE e.ticker
           WHEN 'IBM' THEN JSON_OBJECT('id','ibm-blue','primaryColor','#f4f8ff','accentColor','#4589ff','backgroundColor','#071a35','panelColor','rgba(13, 45, 87, 0.86)','borderColor','rgba(69, 137, 255, 0.30)','textColor','#f4f8ff','mutedColor','#abc4e8','contrastMode','DARK')
           WHEN 'MSFT' THEN JSON_OBJECT('id','microsoft-window','primaryColor','#f4f8ff','accentColor','#00a4ef','backgroundColor','#071a2a','panelColor','rgba(12, 52, 76, 0.86)','borderColor','rgba(0, 164, 239, 0.30)','textColor','#f4f8ff','mutedColor','#abd0e0','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED', 'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       CASE e.ticker
           WHEN 'IBM' THEN 'https://commons.wikimedia.org/wiki/File:IBM_logo.svg'
           WHEN 'MSFT' THEN 'https://commons.wikimedia.org/wiki/File:Microsoft_logo.svg'
       END,
       'APPROVED', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)), 'codex:brand-seed-2026-12-23-wikimedia'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('IBM','MSFT')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
