INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id, e.contract_address, e.ticker,
       COALESCE(p.display_name, p.legal_name, e.ticker), COALESCE(p.exchange_name, 'Exchange unavailable'),
       COALESCE(p.sector, 'Asset context pending'),
       CONCAT('Company identity is linked to the controlled brand artwork source for ', e.ticker, '.'),
       'GENERIC_MARKET',
       CONCAT('/assets/brands/', CASE e.ticker
           WHEN 'DDOG' THEN 'datadog' WHEN 'DOCN' THEN 'digitalocean' WHEN 'FIG' THEN 'figma'
           WHEN 'GE' THEN 'generalelectric' WHEN 'MDB' THEN 'mongodb' WHEN 'NET' THEN 'cloudflare'
           WHEN 'PATH' THEN 'uipath' WHEN 'PYPL' THEN 'paypal' WHEN 'SNOW' THEN 'snowflake'
           WHEN 'TSEM' THEN 'tower' WHEN 'TTWO' THEN 'taketwointeractivesoftware' END, '.svg'),
       CASE e.ticker
           WHEN 'DDOG' THEN JSON_OBJECT('id','datadog-purple','primaryColor','#fbf7ff','accentColor','#632ca6','backgroundColor','#160d20','panelColor','rgba(52, 24, 74, 0.86)','borderColor','rgba(99, 44, 166, 0.30)','textColor','#fbf7ff','mutedColor','#c8b6d7','contrastMode','DARK')
           WHEN 'DOCN' THEN JSON_OBJECT('id','digitalocean-blue','primaryColor','#f1f8ff','accentColor','#0080ff','backgroundColor','#071a31','panelColor','rgba(11, 44, 83, 0.86)','borderColor','rgba(0, 128, 255, 0.30)','textColor','#f1f8ff','mutedColor','#a9c7e5','contrastMode','DARK')
           WHEN 'FIG' THEN JSON_OBJECT('id','figma-orange','primaryColor','#fff5f1','accentColor','#f24e1e','backgroundColor','#1b100b','panelColor','rgba(75, 36, 20, 0.86)','borderColor','rgba(242, 78, 30, 0.30)','textColor','#fff5f1','mutedColor','#dfb39f','contrastMode','DARK')
           WHEN 'GE' THEN JSON_OBJECT('id','ge-blue','primaryColor','#f1f8ff','accentColor','#0870d8','backgroundColor','#07182c','panelColor','rgba(10, 44, 79, 0.86)','borderColor','rgba(8, 112, 216, 0.30)','textColor','#f1f8ff','mutedColor','#aac5df','contrastMode','DARK')
           WHEN 'MDB' THEN JSON_OBJECT('id','mongodb-green','primaryColor','#f2fff3','accentColor','#47a248','backgroundColor','#0b1d0d','panelColor','rgba(23, 67, 27, 0.86)','borderColor','rgba(71, 162, 72, 0.30)','textColor','#f2fff3','mutedColor','#abd2ad','contrastMode','DARK')
           WHEN 'NET' THEN JSON_OBJECT('id','cloudflare-orange','primaryColor','#fff8ef','accentColor','#f38020','backgroundColor','#1b1208','panelColor','rgba(73, 46, 17, 0.86)','borderColor','rgba(243, 128, 32, 0.30)','textColor','#fff8ef','mutedColor','#dfbd98','contrastMode','DARK')
           WHEN 'PATH' THEN JSON_OBJECT('id','uipath-orange','primaryColor','#fff5f1','accentColor','#fa4616','backgroundColor','#1c100a','panelColor','rgba(77, 34, 19, 0.86)','borderColor','rgba(250, 70, 22, 0.30)','textColor','#fff5f1','mutedColor','#dfad99','contrastMode','DARK')
           WHEN 'PYPL' THEN JSON_OBJECT('id','paypal-blue','primaryColor','#f1f7ff','accentColor','#002991','backgroundColor','#08112b','panelColor','rgba(16, 34, 78, 0.86)','borderColor','rgba(0, 41, 145, 0.30)','textColor','#f1f7ff','mutedColor','#aab8dd','contrastMode','DARK')
           WHEN 'SNOW' THEN JSON_OBJECT('id','snowflake-blue','primaryColor','#f1fbff','accentColor','#29b5e8','backgroundColor','#071b26','panelColor','rgba(11, 55, 73, 0.86)','borderColor','rgba(41, 181, 232, 0.30)','textColor','#f1fbff','mutedColor','#a9d0dc','contrastMode','DARK')
           WHEN 'TSEM' THEN JSON_OBJECT('id','tower-cyan','primaryColor','#effcff','accentColor','#00caf4','backgroundColor','#061d24','panelColor','rgba(8, 64, 77, 0.86)','borderColor','rgba(0, 202, 244, 0.30)','textColor','#effcff','mutedColor','#a9d4db','contrastMode','DARK')
           WHEN 'TTWO' THEN JSON_OBJECT('id','take-two-ink','primaryColor','#f4f4f5','accentColor','#a7a7a7','backgroundColor','#111111','panelColor','rgba(35, 35, 35, 0.86)','borderColor','rgba(167, 167, 167, 0.25)','textColor','#f4f4f5','mutedColor','#b7b7b9','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED', 'SIMPLE_ICONS_CC0',
       CONCAT('https://github.com/simple-icons/simple-icons/blob/develop/icons/', CASE e.ticker
           WHEN 'DDOG' THEN 'datadog' WHEN 'DOCN' THEN 'digitalocean' WHEN 'FIG' THEN 'figma'
           WHEN 'GE' THEN 'generalelectric' WHEN 'MDB' THEN 'mongodb' WHEN 'NET' THEN 'cloudflare'
           WHEN 'PATH' THEN 'uipath' WHEN 'PYPL' THEN 'paypal' WHEN 'SNOW' THEN 'snowflake'
           WHEN 'TSEM' THEN 'tower' WHEN 'TTWO' THEN 'taketwointeractivesoftware' END, '.svg'),
       'APPROVED', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)), 'codex:brand-seed-2026-12-23'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('DDOG','DOCN','FIG','GE','MDB','NET','PATH','PYPL','SNOW','TSEM','TTWO')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
