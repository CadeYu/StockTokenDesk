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
           WHEN 'ANT' THEN 'anthropic'
           WHEN 'AMD' THEN 'amd'
           WHEN 'AVGO' THEN 'broadcom'
           WHEN 'BA' THEN 'boeing'
           WHEN 'BB' THEN 'blackberry'
           WHEN 'COIN' THEN 'coinbase'
           WHEN 'F' THEN 'ford'
           WHEN 'INTC' THEN 'intel'
           WHEN 'META' THEN 'meta'
           WHEN 'NFLX' THEN 'netflix'
           WHEN 'NVDA' THEN 'nvidia'
           WHEN 'PLTR' THEN 'palantir'
           WHEN 'SHOP' THEN 'shopify'
           WHEN 'TSLA' THEN 'tesla'
           WHEN 'UBER' THEN 'uber'
           WHEN 'V' THEN 'visa'
           WHEN 'ZM' THEN 'zoom'
       END, '.svg'),
       CASE e.ticker
           WHEN 'ANT' THEN JSON_OBJECT('id','anthropic-ink','primaryColor','#f5f5f5','accentColor','#191919','backgroundColor','#111111','panelColor','rgba(29, 29, 29, 0.86)','borderColor','rgba(245, 245, 245, 0.24)','textColor','#f5f5f5','mutedColor','#b8b8b8','contrastMode','DARK')
           WHEN 'AMD' THEN JSON_OBJECT('id','amd-red','primaryColor','#f8fafc','accentColor','#ed1c24','backgroundColor','#190b0d','panelColor','rgba(55, 16, 19, 0.86)','borderColor','rgba(237, 28, 36, 0.28)','textColor','#fff4f4','mutedColor','#d6a8aa','contrastMode','DARK')
           WHEN 'AVGO' THEN JSON_OBJECT('id','broadcom-red','primaryColor','#fff5f5','accentColor','#e31837','backgroundColor','#190a0e','panelColor','rgba(56, 17, 25, 0.86)','borderColor','rgba(227, 24, 55, 0.28)','textColor','#fff5f5','mutedColor','#d7a5ae','contrastMode','DARK')
           WHEN 'BA' THEN JSON_OBJECT('id','boeing-blue','primaryColor','#f3f7ff','accentColor','#1d439c','backgroundColor','#0a1530','panelColor','rgba(17, 36, 79, 0.86)','borderColor','rgba(29, 67, 156, 0.32)','textColor','#f3f7ff','mutedColor','#a9b9dc','contrastMode','DARK')
           WHEN 'BB' THEN JSON_OBJECT('id','blackberry-ink','primaryColor','#f5f5f5','accentColor','#8a8a8a','backgroundColor','#111111','panelColor','rgba(32, 32, 32, 0.86)','borderColor','rgba(245, 245, 245, 0.22)','textColor','#f5f5f5','mutedColor','#b9b9b9','contrastMode','DARK')
           WHEN 'COIN' THEN JSON_OBJECT('id','coinbase-blue','primaryColor','#f2f7ff','accentColor','#0052ff','backgroundColor','#07152f','panelColor','rgba(11, 34, 78, 0.86)','borderColor','rgba(0, 82, 255, 0.30)','textColor','#f2f7ff','mutedColor','#aabde1','contrastMode','DARK')
           WHEN 'F' THEN JSON_OBJECT('id','ford-blue','primaryColor','#f2f7ff','accentColor','#00274e','backgroundColor','#071323','panelColor','rgba(11, 32, 57, 0.86)','borderColor','rgba(0, 39, 78, 0.34)','textColor','#f2f7ff','mutedColor','#aab9cd','contrastMode','DARK')
           WHEN 'INTC' THEN JSON_OBJECT('id','intel-blue','primaryColor','#f2fbff','accentColor','#0071c5','backgroundColor','#071a29','panelColor','rgba(10, 44, 68, 0.86)','borderColor','rgba(0, 113, 197, 0.30)','textColor','#f2fbff','mutedColor','#a8c4d8','contrastMode','DARK')
           WHEN 'META' THEN JSON_OBJECT('id','meta-blue','primaryColor','#f2f7ff','accentColor','#0467df','backgroundColor','#081630','panelColor','rgba(15, 38, 82, 0.86)','borderColor','rgba(4, 103, 223, 0.30)','textColor','#f2f7ff','mutedColor','#aabfe2','contrastMode','DARK')
           WHEN 'NFLX' THEN JSON_OBJECT('id','netflix-red','primaryColor','#fff3f3','accentColor','#e50914','backgroundColor','#1b080a','panelColor','rgba(62, 13, 17, 0.86)','borderColor','rgba(229, 9, 20, 0.30)','textColor','#fff3f3','mutedColor','#dba7aa','contrastMode','DARK')
           WHEN 'NVDA' THEN JSON_OBJECT('id','nvidia-green','primaryColor','#f3fff0','accentColor','#76b900','backgroundColor','#0b1c0b','panelColor','rgba(21, 61, 18, 0.86)','borderColor','rgba(118, 185, 0, 0.30)','textColor','#f3fff0','mutedColor','#acd29a','contrastMode','DARK')
           WHEN 'PLTR' THEN JSON_OBJECT('id','palantir-ink','primaryColor','#f4f5f7','accentColor','#7d8590','backgroundColor','#111315','panelColor','rgba(32, 35, 39, 0.86)','borderColor','rgba(125, 133, 144, 0.28)','textColor','#f4f5f7','mutedColor','#b1b6bf','contrastMode','DARK')
           WHEN 'SHOP' THEN JSON_OBJECT('id','shopify-green','primaryColor','#f2fff4','accentColor','#7ab55c','backgroundColor','#102014','panelColor','rgba(31, 67, 39, 0.86)','borderColor','rgba(122, 181, 92, 0.30)','textColor','#f2fff4','mutedColor','#afd0a4','contrastMode','DARK')
           WHEN 'TSLA' THEN JSON_OBJECT('id','tesla-red','primaryColor','#fff3f3','accentColor','#cc0000','backgroundColor','#1b0808','panelColor','rgba(62, 13, 13, 0.86)','borderColor','rgba(204, 0, 0, 0.30)','textColor','#fff3f3','mutedColor','#d9a7a7','contrastMode','DARK')
           WHEN 'UBER' THEN JSON_OBJECT('id','uber-ink','primaryColor','#f4f4f5','accentColor','#a7a7a7','backgroundColor','#111111','panelColor','rgba(35, 35, 35, 0.86)','borderColor','rgba(167, 167, 167, 0.25)','textColor','#f4f4f5','mutedColor','#b7b7b9','contrastMode','DARK')
           WHEN 'V' THEN JSON_OBJECT('id','visa-blue','primaryColor','#f2f7ff','accentColor','#1a1f71','backgroundColor','#0a1030','panelColor','rgba(17, 29, 79, 0.86)','borderColor','rgba(26, 31, 113, 0.32)','textColor','#f2f7ff','mutedColor','#aab6dc','contrastMode','DARK')
           WHEN 'ZM' THEN JSON_OBJECT('id','zoom-blue','primaryColor','#f1f7ff','accentColor','#0b5cff','backgroundColor','#071632','panelColor','rgba(13, 42, 91, 0.86)','borderColor','rgba(11, 92, 255, 0.30)','textColor','#f1f7ff','mutedColor','#aabfe4','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'SIMPLE_ICONS_CC0',
       CONCAT('https://github.com/simple-icons/simple-icons/blob/develop/icons/', CASE e.ticker
           WHEN 'ANT' THEN 'anthropic'
           WHEN 'AMD' THEN 'amd'
           WHEN 'AVGO' THEN 'broadcom'
           WHEN 'BA' THEN 'boeing'
           WHEN 'BB' THEN 'blackberry'
           WHEN 'COIN' THEN 'coinbase'
           WHEN 'F' THEN 'ford'
           WHEN 'INTC' THEN 'intel'
           WHEN 'META' THEN 'meta'
           WHEN 'NFLX' THEN 'netflix'
           WHEN 'NVDA' THEN 'nvidia'
           WHEN 'PLTR' THEN 'palantir'
           WHEN 'SHOP' THEN 'shopify'
           WHEN 'TSLA' THEN 'tesla'
           WHEN 'UBER' THEN 'uber'
           WHEN 'V' THEN 'visa'
           WHEN 'ZM' THEN 'zoom'
       END, '.svg'),
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p
  ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('ANT','AMD','AVGO','BA','BB','COIN','F','INTC','META','NFLX','NVDA','PLTR','SHOP','TSLA','UBER','V','ZM')
  AND NOT EXISTS (
      SELECT 1 FROM asset_presentation existing
      WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address
  );
