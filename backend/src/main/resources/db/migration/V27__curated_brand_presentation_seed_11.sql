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
           WHEN 'MSTR' THEN 'Strategy is presented with its public wordmark; the underlying security identity remains Strategy Inc.'
           WHEN 'NOW' THEN 'ServiceNow is presented with its public wordmark; the underlying security identity remains ServiceNow, Inc.'
           WHEN 'RKLB' THEN 'Rocket Lab is presented with its public wordmark; the underlying security identity remains Rocket Lab Corporation.'
           WHEN 'RIVN' THEN 'Rivian is presented with its public wordmark; the underlying security identity remains Rivian Automotive, Inc.'
       END,
       CASE e.ticker
           WHEN 'MSTR' THEN 'STRATEGY_DIGITAL_ASSETS'
           WHEN 'NOW' THEN 'SERVICENOW_WORKFLOWS'
           WHEN 'RKLB' THEN 'ROCKETLAB_SPACE'
           WHEN 'RIVN' THEN 'RIVIAN_ELECTRIC_MOBILITY'
       END,
       CASE e.ticker
           WHEN 'MSTR' THEN '/assets/brands/microstrategy.svg'
           WHEN 'NOW' THEN '/assets/brands/servicenow.svg'
           WHEN 'RKLB' THEN '/assets/brands/rocketlab.svg'
           WHEN 'RIVN' THEN '/assets/brands/rivian.svg'
       END,
       CASE e.ticker
           WHEN 'MSTR' THEN JSON_OBJECT('id','strategy-orange','primaryColor','#fff7ef','accentColor','#f26b21','backgroundColor','#28150d','panelColor','rgba(86, 42, 19, 0.86)','borderColor','rgba(242, 107, 33, 0.30)','textColor','#fff7ef','mutedColor','#dfb69c','contrastMode','DARK')
           WHEN 'NOW' THEN JSON_OBJECT('id','servicenow-green','primaryColor','#f1fff9','accentColor','#62d84e','backgroundColor','#0a211d','panelColor','rgba(17, 70, 57, 0.86)','borderColor','rgba(98, 216, 78, 0.30)','textColor','#f1fff9','mutedColor','#abd6c5','contrastMode','DARK')
           WHEN 'RKLB' THEN JSON_OBJECT('id','rocketlab-blue','primaryColor','#f2f8ff','accentColor','#00a5e5','backgroundColor','#071c32','panelColor','rgba(10, 49, 85, 0.86)','borderColor','rgba(0, 165, 229, 0.30)','textColor','#f2f8ff','mutedColor','#acd0e1','contrastMode','DARK')
           WHEN 'RIVN' THEN JSON_OBJECT('id','rivian-green','primaryColor','#f2fff8','accentColor','#5cc8a1','backgroundColor','#09231f','panelColor','rgba(16, 70, 59, 0.86)','borderColor','rgba(92, 200, 161, 0.30)','textColor','#f2fff8','mutedColor','#acd8c7','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       CASE e.ticker
           WHEN 'MSTR' THEN 'https://commons.wikimedia.org/wiki/File:MicroStrategy_logo.svg'
           WHEN 'NOW' THEN 'https://commons.wikimedia.org/wiki/File:ServiceNow_logo.svg'
           WHEN 'RKLB' THEN 'https://commons.wikimedia.org/wiki/File:Rocket_Lab_logo.svg'
           WHEN 'RIVN' THEN 'https://commons.wikimedia.org/wiki/File:Rivian_logo.svg'
       END,
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23-wikimedia-batch-6'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('MSTR','NOW','RKLB','RIVN')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
