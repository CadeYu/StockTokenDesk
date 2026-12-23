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
           WHEN 'GME' THEN 'GameStop is presented with its public retail gaming mark; the underlying security identity remains GameStop Corp.'
           WHEN 'SOFI' THEN 'SoFi is presented with its public financial-services mark; the underlying security identity remains SoFi Technologies, Inc.'
       END,
       CASE e.ticker
           WHEN 'GME' THEN 'GAMESTOP_RETAIL_GAMING'
           WHEN 'SOFI' THEN 'SOFI_DIGITAL_FINANCE'
       END,
       CASE e.ticker
           WHEN 'GME' THEN '/assets/brands/gamestop.svg'
           WHEN 'SOFI' THEN '/assets/brands/sofi.svg'
       END,
       CASE e.ticker
           WHEN 'GME' THEN JSON_OBJECT('id','gamestop-red','primaryColor','#fff6f6','accentColor','#e21b23','backgroundColor','#240b0d','panelColor','rgba(78, 18, 24, 0.86)','borderColor','rgba(226, 27, 35, 0.30)','textColor','#fff6f6','mutedColor','#dfadb1','contrastMode','DARK')
           WHEN 'SOFI' THEN JSON_OBJECT('id','sofi-purple','primaryColor','#f8f3ff','accentColor','#6936d7','backgroundColor','#17102c','panelColor','rgba(51, 31, 100, 0.86)','borderColor','rgba(105, 54, 215, 0.30)','textColor','#f8f3ff','mutedColor','#c4afe7','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       CASE e.ticker
           WHEN 'GME' THEN 'https://commons.wikimedia.org/wiki/File:GameStop_Logo.svg'
           WHEN 'SOFI' THEN 'https://commons.wikimedia.org/wiki/File:SoFi_logo.svg'
       END,
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23-wikimedia-batch-5'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('GME','SOFI')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
