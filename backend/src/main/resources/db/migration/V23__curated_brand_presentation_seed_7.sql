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
           WHEN 'AMZN' THEN 'Amazon is presented with its public wordmark; the underlying security identity remains Amazon.com, Inc.'
           WHEN 'COST' THEN 'Costco is presented with its public wholesale brand mark; the underlying security identity remains Costco Wholesale Corporation.'
           WHEN 'CRM' THEN 'Salesforce is presented with its public cloud brand mark; the underlying security identity remains Salesforce, Inc.'
       END,
       CASE e.ticker
           WHEN 'AMZN' THEN 'AMAZON_COMMERCE'
           WHEN 'COST' THEN 'COSTCO_WHOLESALE'
           WHEN 'CRM' THEN 'SALESFORCE_CLOUD'
       END,
       CASE e.ticker
           WHEN 'AMZN' THEN '/assets/brands/amazon.svg'
           WHEN 'COST' THEN '/assets/brands/costco.svg'
           WHEN 'CRM' THEN '/assets/brands/salesforce.svg'
       END,
       CASE e.ticker
           WHEN 'AMZN' THEN JSON_OBJECT('id','amazon-orange','primaryColor','#f6fbff','accentColor','#ff9900','backgroundColor','#101b2b','panelColor','rgba(22, 42, 66, 0.86)','borderColor','rgba(255, 153, 0, 0.30)','textColor','#f6fbff','mutedColor','#b1c4d9','contrastMode','DARK')
           WHEN 'COST' THEN JSON_OBJECT('id','costco-red','primaryColor','#fff7f7','accentColor','#e31837','backgroundColor','#230c13','panelColor','rgba(78, 19, 31, 0.86)','borderColor','rgba(227, 24, 55, 0.30)','textColor','#fff7f7','mutedColor','#dfadb6','contrastMode','DARK')
           WHEN 'CRM' THEN JSON_OBJECT('id','salesforce-blue','primaryColor','#f2fbff','accentColor','#0d9dda','backgroundColor','#071c2b','panelColor','rgba(10, 57, 83, 0.86)','borderColor','rgba(13, 157, 218, 0.30)','textColor','#f2fbff','mutedColor','#abd0df','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       CASE e.ticker
           WHEN 'AMZN' THEN 'https://commons.wikimedia.org/wiki/File:Amazon_logo.svg'
           WHEN 'COST' THEN 'https://commons.wikimedia.org/wiki/File:Costco_Wholesale_logo_2010-10-26.svg'
           WHEN 'CRM' THEN 'https://commons.wikimedia.org/wiki/File:Salesforce.com_logo.svg'
       END,
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23-wikimedia-batch-2'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('AMZN','COST','CRM')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
