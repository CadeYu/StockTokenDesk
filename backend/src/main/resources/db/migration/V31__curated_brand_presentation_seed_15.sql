INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id, e.contract_address, e.ticker,
       COALESCE(p.display_name, p.legal_name, e.ticker),
       COALESCE(p.exchange_name, 'Exchange unavailable'),
       COALESCE(p.sector, 'Asset context pending'),
       CASE e.ticker
           WHEN 'FICO' THEN 'FICO is presented with its public wordmark; the underlying security identity remains Fair Isaac Corporation.'
           WHEN 'HII' THEN 'HII is presented with its public wordmark; the underlying security identity remains Huntington Ingalls Industries, Inc.'
           WHEN 'HWM' THEN 'Howmet Aerospace is presented with its public wordmark; the underlying security identity remains Howmet Aerospace Inc.'
           WHEN 'LHX' THEN 'L3Harris is presented with its public wordmark; the underlying security identity remains L3Harris Technologies, Inc.'
           WHEN 'VRT' THEN 'Vertiv is presented with its public wordmark; the underlying security identity remains Vertiv Holdings Co.'
           WHEN 'VST' THEN 'Vistra is presented with its public wordmark; the underlying security identity remains Vistra Corp.'
       END,
       CASE e.ticker
           WHEN 'FICO' THEN 'FICO_ANALYTICS'
           WHEN 'HII' THEN 'HII_SHIPBUILDING'
           WHEN 'HWM' THEN 'HOWMET_AEROSPACE'
           WHEN 'LHX' THEN 'L3HARRIS_DEFENSE_TECHNOLOGY'
           WHEN 'VRT' THEN 'VERTIV_DATA_CENTER_INFRASTRUCTURE'
           WHEN 'VST' THEN 'VISTRA_POWER'
       END,
       CASE e.ticker
           WHEN 'FICO' THEN '/assets/brands/fico.svg'
           WHEN 'HII' THEN '/assets/brands/hii.svg'
           WHEN 'HWM' THEN '/assets/brands/howmet.svg'
           WHEN 'LHX' THEN '/assets/brands/l3harris.svg'
           WHEN 'VRT' THEN '/assets/brands/vertiv.svg'
           WHEN 'VST' THEN '/assets/brands/vistra.svg'
       END,
       CASE e.ticker
           WHEN 'FICO' THEN JSON_OBJECT('id','fico-blue','primaryColor','#f2f8ff','accentColor','#0072ce','backgroundColor','#071b32','panelColor','rgba(11, 48, 86, 0.86)','borderColor','rgba(0, 114, 206, 0.30)','textColor','#f2f8ff','mutedColor','#abc6df','contrastMode','DARK')
           WHEN 'HII' THEN JSON_OBJECT('id','hii-blue','primaryColor','#f2f8ff','accentColor','#005eb8','backgroundColor','#071b32','panelColor','rgba(11, 48, 86, 0.86)','borderColor','rgba(0, 94, 184, 0.30)','textColor','#f2f8ff','mutedColor','#abc6df','contrastMode','DARK')
           WHEN 'HWM' THEN JSON_OBJECT('id','howmet-blue','primaryColor','#f2f8ff','accentColor','#0066b3','backgroundColor','#071b32','panelColor','rgba(11, 48, 86, 0.86)','borderColor','rgba(0, 102, 179, 0.30)','textColor','#f2f8ff','mutedColor','#abc6df','contrastMode','DARK')
           WHEN 'LHX' THEN JSON_OBJECT('id','l3harris-blue','primaryColor','#f2f8ff','accentColor','#0067b1','backgroundColor','#071b32','panelColor','rgba(11, 49, 87, 0.86)','borderColor','rgba(0, 103, 177, 0.30)','textColor','#f2f8ff','mutedColor','#abc6df','contrastMode','DARK')
           WHEN 'VRT' THEN JSON_OBJECT('id','vertiv-green','primaryColor','#f1fff9','accentColor','#00a88f','backgroundColor','#06261f','panelColor','rgba(8, 76, 61, 0.86)','borderColor','rgba(0, 168, 143, 0.30)','textColor','#f1fff9','mutedColor','#abd8cd','contrastMode','DARK')
           WHEN 'VST' THEN JSON_OBJECT('id','vistra-blue','primaryColor','#f2f8ff','accentColor','#0066cc','backgroundColor','#071b32','panelColor','rgba(11, 48, 86, 0.86)','borderColor','rgba(0, 102, 204, 0.30)','textColor','#f2f8ff','mutedColor','#abc6df','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)), 'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       CASE e.ticker
           WHEN 'FICO' THEN 'https://commons.wikimedia.org/wiki/File:FICO_logo.svg'
           WHEN 'HII' THEN 'https://commons.wikimedia.org/wiki/File:Huntington_Ingalls_Industries_logo.svg'
           WHEN 'HWM' THEN 'https://commons.wikimedia.org/wiki/File:Howmet_Aerospace_logo.svg'
           WHEN 'LHX' THEN 'https://commons.wikimedia.org/wiki/File:L3Harris_Technologies_logo.svg'
           WHEN 'VRT' THEN 'https://commons.wikimedia.org/wiki/File:Vertiv_logo.svg'
           WHEN 'VST' THEN 'https://commons.wikimedia.org/wiki/File:Vistra_logo.svg'
       END,
       'APPROVED', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23-wikimedia-batch-10'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('FICO','HII','HWM','LHX','VRT','VST')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
