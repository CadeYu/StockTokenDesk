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
           WHEN 'BABA' THEN 'Alibaba is presented with its public wordmark; the underlying security identity remains Alibaba Group Holding Limited.'
           WHEN 'COHR' THEN 'Coherent is presented with its public wordmark; the underlying security identity remains Coherent Corp.'
           WHEN 'CRWD' THEN 'CrowdStrike is presented with its public wordmark; the underlying security identity remains CrowdStrike Holdings, Inc.'
       END,
       CASE e.ticker
           WHEN 'BABA' THEN 'ALIBABA_DIGITAL_COMMERCE'
           WHEN 'COHR' THEN 'COHERENT_PHOTONICS'
           WHEN 'CRWD' THEN 'CROWDSTRIKE_CYBERSECURITY'
       END,
       CASE e.ticker
           WHEN 'BABA' THEN '/assets/brands/alibaba.svg'
           WHEN 'COHR' THEN '/assets/brands/coherent.svg'
           WHEN 'CRWD' THEN '/assets/brands/crowdstrike.svg'
       END,
       CASE e.ticker
           WHEN 'BABA' THEN JSON_OBJECT('id','alibaba-orange','primaryColor','#fff8f1','accentColor','#ff6a00','backgroundColor','#2b1609','panelColor','rgba(91, 43, 13, 0.86)','borderColor','rgba(255, 106, 0, 0.30)','textColor','#fff8f1','mutedColor','#dfb99e','contrastMode','DARK')
           WHEN 'COHR' THEN JSON_OBJECT('id','coherent-blue','primaryColor','#f2f8ff','accentColor','#0066b3','backgroundColor','#071b32','panelColor','rgba(11, 48, 87, 0.86)','borderColor','rgba(0, 102, 179, 0.30)','textColor','#f2f8ff','mutedColor','#abc6df','contrastMode','DARK')
           WHEN 'CRWD' THEN JSON_OBJECT('id','crowdstrike-red','primaryColor','#fff6f6','accentColor','#e01e37','backgroundColor','#260b11','panelColor','rgba(83, 18, 32, 0.86)','borderColor','rgba(224, 30, 55, 0.30)','textColor','#fff6f6','mutedColor','#dfadb7','contrastMode','DARK')
       END,
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       CASE e.ticker
           WHEN 'BABA' THEN 'https://commons.wikimedia.org/wiki/File:Alibaba_en_logo.svg'
           WHEN 'COHR' THEN 'https://commons.wikimedia.org/wiki/File:Coherent_logo.svg'
           WHEN 'CRWD' THEN 'https://commons.wikimedia.org/wiki/File:CrowdStrike_logo.svg'
       END,
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23-wikimedia-batch-7'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker IN ('BABA','COHR','CRWD')
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
