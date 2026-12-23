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
           WHEN 'CSCO' THEN 'cisco'
           WHEN 'DELL' THEN 'dell'
           WHEN 'FTNT' THEN 'fortinet'
           WHEN 'INTU' THEN 'intuit'
           WHEN 'MCD' THEN 'mcdonalds'
           WHEN 'PANW' THEN 'paloaltonetworks'
           WHEN 'QCOM' THEN 'qualcomm'
           WHEN 'RDDT' THEN 'reddit'
           WHEN 'TEAM' THEN 'atlassian'
       END, '.svg'),
       CASE e.ticker
           WHEN 'CSCO' THEN JSON_OBJECT('id','cisco-blue','primaryColor','#f1fbff','accentColor','#1ba0d7','backgroundColor','#071b25','panelColor','rgba(12, 51, 68, 0.86)','borderColor','rgba(27, 160, 215, 0.30)','textColor','#f1fbff','mutedColor','#acd0df','contrastMode','DARK')
           WHEN 'DELL' THEN JSON_OBJECT('id','dell-blue','primaryColor','#f1fbff','accentColor','#007db8','backgroundColor','#071a28','panelColor','rgba(10, 48, 71, 0.86)','borderColor','rgba(0, 125, 184, 0.30)','textColor','#f1fbff','mutedColor','#a9c7d6','contrastMode','DARK')
           WHEN 'FTNT' THEN JSON_OBJECT('id','fortinet-red','primaryColor','#fff3f2','accentColor','#ee3124','backgroundColor','#1a0908','panelColor','rgba(60, 17, 14, 0.86)','borderColor','rgba(238, 49, 36, 0.30)','textColor','#fff3f2','mutedColor','#d8aaa6','contrastMode','DARK')
           WHEN 'INTU' THEN JSON_OBJECT('id','intuit-blue','primaryColor','#f1f7ff','accentColor','#236cff','backgroundColor','#081633','panelColor','rgba(15, 41, 91, 0.86)','borderColor','rgba(35, 108, 255, 0.30)','textColor','#f1f7ff','mutedColor','#acc0e6','contrastMode','DARK')
           WHEN 'MCD' THEN JSON_OBJECT('id','mcdonalds-gold','primaryColor','#fffbea','accentColor','#fbc817','backgroundColor','#211905','panelColor','rgba(72, 54, 10, 0.86)','borderColor','rgba(251, 200, 23, 0.30)','textColor','#fffbea','mutedColor','#dfc97d','contrastMode','DARK')
           WHEN 'PANW' THEN JSON_OBJECT('id','palo-alto-orange','primaryColor','#fff6f0','accentColor','#f04e23','backgroundColor','#1d1009','panelColor','rgba(67, 31, 16, 0.86)','borderColor','rgba(240, 78, 35, 0.30)','textColor','#fff6f0','mutedColor','#ddb09d','contrastMode','DARK')
           WHEN 'QCOM' THEN JSON_OBJECT('id','qualcomm-blue','primaryColor','#f2f6ff','accentColor','#3253dc','backgroundColor','#0b1230','panelColor','rgba(24, 38, 100, 0.86)','borderColor','rgba(50, 83, 220, 0.30)','textColor','#f2f6ff','mutedColor','#abb8de','contrastMode','DARK')
           WHEN 'RDDT' THEN JSON_OBJECT('id','reddit-orange','primaryColor','#fff5ef','accentColor','#ff4500','backgroundColor','#1e0c06','panelColor','rgba(73, 30, 14, 0.86)','borderColor','rgba(255, 69, 0, 0.30)','textColor','#fff5ef','mutedColor','#e0b29d','contrastMode','DARK')
           WHEN 'TEAM' THEN JSON_OBJECT('id','atlassian-blue','primaryColor','#f1f7ff','accentColor','#0052cc','backgroundColor','#071733','panelColor','rgba(11, 44, 92, 0.86)','borderColor','rgba(0, 82, 204, 0.30)','textColor','#f1f7ff','mutedColor','#a9bfe2','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'SIMPLE_ICONS_CC0',
       CONCAT('https://github.com/simple-icons/simple-icons/blob/develop/icons/', CASE e.ticker
           WHEN 'CSCO' THEN 'cisco'
           WHEN 'DELL' THEN 'dell'
           WHEN 'FTNT' THEN 'fortinet'
           WHEN 'INTU' THEN 'intuit'
           WHEN 'MCD' THEN 'mcdonalds'
           WHEN 'PANW' THEN 'paloaltonetworks'
           WHEN 'QCOM' THEN 'qualcomm'
           WHEN 'RDDT' THEN 'reddit'
           WHEN 'TEAM' THEN 'atlassian'
       END, '.svg'),
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p
  ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('CSCO','DELL','FTNT','INTU','MCD','PANW','QCOM','RDDT','TEAM')
  AND NOT EXISTS (
      SELECT 1 FROM asset_presentation existing
      WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address
  );
