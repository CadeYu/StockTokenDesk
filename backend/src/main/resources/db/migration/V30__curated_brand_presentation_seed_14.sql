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
           WHEN 'WDC' THEN 'Western Digital is presented with its public wordmark; the underlying security identity remains Western Digital Corporation.'
           WHEN 'LULU' THEN 'lululemon is presented with its public wordmark; the underlying security identity remains lululemon athletica inc.'
           WHEN 'UNH' THEN 'UnitedHealth Group is presented with its public wordmark; the underlying security identity remains UnitedHealth Group Incorporated.'
           WHEN 'WDAY' THEN 'Workday is presented with its public wordmark; the underlying security identity remains Workday, Inc.'
       END,
       CASE e.ticker
           WHEN 'WDC' THEN 'WESTERN_DIGITAL_STORAGE'
           WHEN 'LULU' THEN 'LULULEMON_ATHLETIC_APPAREL'
           WHEN 'UNH' THEN 'UNITEDHEALTH_HEALTHCARE'
           WHEN 'WDAY' THEN 'WORKDAY_ENTERPRISE_SOFTWARE'
       END,
       CASE e.ticker
           WHEN 'WDC' THEN '/assets/brands/westerndigital.svg'
           WHEN 'LULU' THEN '/assets/brands/lululemon.svg'
           WHEN 'UNH' THEN '/assets/brands/unitedhealth.svg'
           WHEN 'WDAY' THEN '/assets/brands/workday.svg'
       END,
       CASE e.ticker
           WHEN 'WDC' THEN JSON_OBJECT('id','western-digital-blue','primaryColor','#f2f8ff','accentColor','#0067b1','backgroundColor','#071b32','panelColor','rgba(11, 49, 87, 0.86)','borderColor','rgba(0, 103, 177, 0.30)','textColor','#f2f8ff','mutedColor','#abc6df','contrastMode','DARK')
           WHEN 'LULU' THEN JSON_OBJECT('id','lululemon-red','primaryColor','#fff6f6','accentColor','#d31334','backgroundColor','#260b11','panelColor','rgba(83, 18, 32, 0.86)','borderColor','rgba(211, 19, 52, 0.30)','textColor','#fff6f6','mutedColor','#dfadb7','contrastMode','DARK')
           WHEN 'UNH' THEN JSON_OBJECT('id','unitedhealth-blue','primaryColor','#f2f8ff','accentColor','#005eb8','backgroundColor','#071c32','panelColor','rgba(10, 49, 87, 0.86)','borderColor','rgba(0, 94, 184, 0.30)','textColor','#f2f8ff','mutedColor','#abc6df','contrastMode','DARK')
           WHEN 'WDAY' THEN JSON_OBJECT('id','workday-red','primaryColor','#fff6f6','accentColor','#f05a5b','backgroundColor','#260e13','panelColor','rgba(83, 28, 33, 0.86)','borderColor','rgba(240, 90, 91, 0.30)','textColor','#fff6f6','mutedColor','#dfb0b1','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       CASE e.ticker
           WHEN 'WDC' THEN 'https://commons.wikimedia.org/wiki/File:Western_Digital_logo.svg'
           WHEN 'LULU' THEN 'https://commons.wikimedia.org/wiki/File:Lululemon_Athletica_logo.svg'
           WHEN 'UNH' THEN 'https://commons.wikimedia.org/wiki/File:UnitedHealth_Group_logo.svg'
           WHEN 'WDAY' THEN 'https://commons.wikimedia.org/wiki/File:Workday_logo.svg'
       END,
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23-wikimedia-batch-9'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('WDC','LULU','UNH','WDAY')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
