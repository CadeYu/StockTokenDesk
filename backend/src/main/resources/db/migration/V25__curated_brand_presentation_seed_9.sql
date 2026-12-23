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
           WHEN 'MU' THEN 'Micron is presented with its public wordmark; the underlying security identity remains Micron Technology, Inc.'
           WHEN 'ASML' THEN 'ASML is presented with its public wordmark; the underlying security identity remains ASML Holding N.V.'
           WHEN 'PFE' THEN 'Pfizer is presented with its public wordmark; the underlying security identity remains Pfizer Inc.'
           WHEN 'LMT' THEN 'Lockheed Martin is presented with its public wordmark; the underlying security identity remains Lockheed Martin Corporation.'
           WHEN 'SNAP' THEN 'Snap is presented with its public wordmark; the underlying security identity remains Snap Inc.'
       END,
       CASE e.ticker
           WHEN 'MU' THEN 'MICRON_MEMORY'
           WHEN 'ASML' THEN 'ASML_LITHOGRAPHY'
           WHEN 'PFE' THEN 'PFIZER_HEALTHCARE'
           WHEN 'LMT' THEN 'LOCKHEED_AEROSPACE'
           WHEN 'SNAP' THEN 'SNAP_CAMERA_PLATFORM'
       END,
       CASE e.ticker
           WHEN 'MU' THEN '/assets/brands/micron.svg'
           WHEN 'ASML' THEN '/assets/brands/asml.svg'
           WHEN 'PFE' THEN '/assets/brands/pfizer.svg'
           WHEN 'LMT' THEN '/assets/brands/lockheedmartin.svg'
           WHEN 'SNAP' THEN '/assets/brands/snap.svg'
       END,
       CASE e.ticker
           WHEN 'MU' THEN JSON_OBJECT('id','micron-red','primaryColor','#fff6f6','accentColor','#e31837','backgroundColor','#240c13','panelColor','rgba(76, 19, 31, 0.86)','borderColor','rgba(227, 24, 55, 0.30)','textColor','#fff6f6','mutedColor','#dfadb6','contrastMode','DARK')
           WHEN 'ASML' THEN JSON_OBJECT('id','asml-blue','primaryColor','#f2f8ff','accentColor','#0071c5','backgroundColor','#071b31','panelColor','rgba(11, 48, 86, 0.86)','borderColor','rgba(0, 113, 197, 0.30)','textColor','#f2f8ff','mutedColor','#abc6e0','contrastMode','DARK')
           WHEN 'PFE' THEN JSON_OBJECT('id','pfizer-blue','primaryColor','#f2f8ff','accentColor','#0093d0','backgroundColor','#071c2d','panelColor','rgba(10, 54, 82, 0.86)','borderColor','rgba(0, 147, 208, 0.30)','textColor','#f2f8ff','mutedColor','#abd0df','contrastMode','DARK')
           WHEN 'LMT' THEN JSON_OBJECT('id','lockheed-blue','primaryColor','#f2f7ff','accentColor','#0065a8','backgroundColor','#071b31','panelColor','rgba(11, 48, 86, 0.86)','borderColor','rgba(0, 101, 168, 0.30)','textColor','#f2f7ff','mutedColor','#abc5df','contrastMode','DARK')
           WHEN 'SNAP' THEN JSON_OBJECT('id','snap-yellow','primaryColor','#fffbea','accentColor','#fffc00','backgroundColor','#292805','panelColor','rgba(79, 76, 10, 0.86)','borderColor','rgba(255, 252, 0, 0.30)','textColor','#fffbea','mutedColor','#dedb9a','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       CASE e.ticker
           WHEN 'MU' THEN 'https://commons.wikimedia.org/wiki/File:Micron_Technology_logo.svg'
           WHEN 'ASML' THEN 'https://commons.wikimedia.org/wiki/File:ASML_Holding_N.V._logo.svg'
           WHEN 'PFE' THEN 'https://commons.wikimedia.org/wiki/File:Pfizer_logo.svg'
           WHEN 'LMT' THEN 'https://commons.wikimedia.org/wiki/File:Lockheed_Martin_logo.svg'
           WHEN 'SNAP' THEN 'https://commons.wikimedia.org/wiki/File:Snap_Inc._logo.svg'
       END,
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23-wikimedia-batch-4'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('MU','ASML','PFE','LMT','SNAP')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
