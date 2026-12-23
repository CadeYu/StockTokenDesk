INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id, e.contract_address, e.ticker,
       COALESCE(p.display_name, p.legal_name, e.ticker),
       COALESCE(p.exchange_name, 'Exchange unavailable'),
       COALESCE(p.sector, 'Asset context pending'),
       'Tempus AI is presented with its public wordmark; the underlying security identity remains Tempus AI, Inc.',
       'TEMPUS_AI_HEALTHCARE', '/assets/brands/tempus.svg',
       JSON_OBJECT('id','tempus-purple','primaryColor','#f8f4ff','accentColor','#7554d6','backgroundColor','#17102d','panelColor','rgba(52, 32, 103, 0.86)','borderColor','rgba(117, 84, 214, 0.30)','textColor','#f8f4ff','mutedColor','#c4b4e7','contrastMode','DARK'),
       'Latest filing summary is connected separately through SEC Company Facts', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)), 'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN', 'https://commons.wikimedia.org/wiki/File:Tempus_AI_logo.svg',
       'APPROVED', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)), 'codex:brand-seed-2026-12-23-wikimedia-batch-11'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker = 'TEM'
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
