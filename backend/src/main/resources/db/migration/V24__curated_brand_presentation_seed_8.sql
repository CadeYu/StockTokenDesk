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
           WHEN 'ADBE' THEN 'Adobe is presented with its public wordmark; the underlying security identity remains Adobe Inc.'
           WHEN 'ORCL' THEN 'Oracle is presented with its public wordmark; the underlying security identity remains Oracle Corporation.'
           WHEN 'XOM' THEN 'ExxonMobil is presented with its public wordmark; the underlying security identity remains Exxon Mobil Corporation.'
       END,
       CASE e.ticker
           WHEN 'ADBE' THEN 'ADOBE_CREATIVE_CLOUD'
           WHEN 'ORCL' THEN 'ORACLE_DATABASE_CLOUD'
           WHEN 'XOM' THEN 'EXXONMOBIL_ENERGY'
       END,
       CASE e.ticker
           WHEN 'ADBE' THEN '/assets/brands/adobe.svg'
           WHEN 'ORCL' THEN '/assets/brands/oracle.svg'
           WHEN 'XOM' THEN '/assets/brands/exxonmobil.svg'
       END,
       CASE e.ticker
           WHEN 'ADBE' THEN JSON_OBJECT('id','adobe-red','primaryColor','#fff6f6','accentColor','#fa0f00','backgroundColor','#260b0b','panelColor','rgba(83, 21, 18, 0.86)','borderColor','rgba(250, 15, 0, 0.30)','textColor','#fff6f6','mutedColor','#e0b1ad','contrastMode','DARK')
           WHEN 'ORCL' THEN JSON_OBJECT('id','oracle-red','primaryColor','#fff6f6','accentColor','#f80000','backgroundColor','#260b0b','panelColor','rgba(83, 21, 18, 0.86)','borderColor','rgba(248, 0, 0, 0.30)','textColor','#fff6f6','mutedColor','#e0b1ad','contrastMode','DARK')
           WHEN 'XOM' THEN JSON_OBJECT('id','exxon-blue-red','primaryColor','#f4f9ff','accentColor','#e31837','backgroundColor','#0a1a35','panelColor','rgba(18, 47, 95, 0.86)','borderColor','rgba(227, 24, 55, 0.30)','textColor','#f4f9ff','mutedColor','#afc4e6','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       CASE e.ticker
           WHEN 'ADBE' THEN 'https://commons.wikimedia.org/wiki/File:Adobe_logo_and_wordmark_(2017).svg'
           WHEN 'ORCL' THEN 'https://commons.wikimedia.org/wiki/File:Oracle_logo.svg'
           WHEN 'XOM' THEN 'https://commons.wikimedia.org/wiki/File:ExxonMobil_Logo.svg'
       END,
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23-wikimedia-batch-3'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('ADBE','ORCL','XOM')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
