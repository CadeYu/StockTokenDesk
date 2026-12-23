INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id,
       e.contract_address,
       e.ticker,
       COALESCE(p.display_name, p.legal_name, e.ticker),
       COALESCE(p.exchange_name, 'Exchange unavailable'),
       COALESCE(p.sector, 'Asset context pending'),
       CONCAT('Company identity is linked to the controlled brand artwork source for ', e.ticker, '.'),
       'GENERIC_MARKET',
       CONCAT('/assets/brands/', CASE e.ticker
           WHEN 'CRCL' THEN 'circle'
           WHEN 'GOOGL' THEN 'google'
           WHEN 'PL' THEN 'planet'
           WHEN 'SMCI' THEN 'supermicro'
           WHEN 'UPS' THEN 'ups'
       END, '.svg'),
       CASE e.ticker
           WHEN 'CRCL' THEN JSON_OBJECT('id','circle-violet','primaryColor','#f8f5ff','accentColor','#8669ae','backgroundColor','#170f22','panelColor','rgba(48, 29, 67, 0.86)','borderColor','rgba(134, 105, 174, 0.30)','textColor','#f8f5ff','mutedColor','#c7b8d7','contrastMode','DARK')
           WHEN 'GOOGL' THEN JSON_OBJECT('id','google-blue','primaryColor','#f2f7ff','accentColor','#4285f4','backgroundColor','#08182e','panelColor','rgba(18, 47, 91, 0.86)','borderColor','rgba(66, 133, 244, 0.30)','textColor','#f2f7ff','mutedColor','#afc4e6','contrastMode','DARK')
           WHEN 'PL' THEN JSON_OBJECT('id','planet-cyan','primaryColor','#effdff','accentColor','#009db1','backgroundColor','#061c23','panelColor','rgba(8, 62, 73, 0.86)','borderColor','rgba(0, 157, 177, 0.30)','textColor','#effdff','mutedColor','#a9d4da','contrastMode','DARK')
           WHEN 'SMCI' THEN JSON_OBJECT('id','supermicro-navy','primaryColor','#f2f5ff','accentColor','#151f6d','backgroundColor','#080d28','panelColor','rgba(17, 27, 79, 0.86)','borderColor','rgba(21, 31, 109, 0.32)','textColor','#f2f5ff','mutedColor','#abb6df','contrastMode','DARK')
           WHEN 'UPS' THEN JSON_OBJECT('id','ups-brown','primaryColor','#fff8f0','accentColor','#150400','backgroundColor','#1c1008','panelColor','rgba(67, 36, 19, 0.86)','borderColor','rgba(157, 107, 60, 0.30)','textColor','#fff8f0','mutedColor','#d9bca0','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED', 'SIMPLE_ICONS_CC0',
       CONCAT('https://github.com/simple-icons/simple-icons/blob/develop/icons/', CASE e.ticker
           WHEN 'CRCL' THEN 'circle'
           WHEN 'GOOGL' THEN 'google'
           WHEN 'PL' THEN 'planet'
           WHEN 'SMCI' THEN 'supermicro'
           WHEN 'UPS' THEN 'ups'
       END, '.svg'),
       'APPROVED', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)), 'codex:brand-seed-2026-12-23'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('CRCL','GOOGL','PL','SMCI','UPS')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
