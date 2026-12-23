INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id,
       e.contract_address,
       e.ticker,
       COALESCE(p.display_name, p.legal_name, e.ticker),
       COALESCE(p.exchange_name, 'Exchange unavailable'),
       COALESCE(p.sector, 'Asset context pending'),
       'Applied Materials is presented with its public wordmark; the underlying security identity remains Applied Materials, Inc.',
       'APPLIED_MATERIALS_SEMICONDUCTOR_EQUIPMENT',
       '/assets/brands/applied-materials.svg',
       JSON_OBJECT('id','applied-materials-teal','primaryColor','#edf8fb','accentColor','#569bbe','backgroundColor','#071d2b','panelColor','rgba(13, 67, 87, 0.86)','borderColor','rgba(86, 155, 190, 0.30)','textColor','#edf8fb','mutedColor','#abd1df','contrastMode','DARK'),
       'Latest filing summary is connected separately through SEC Company Facts',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED',
       'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       'https://commons.wikimedia.org/wiki/Special:FilePath/Applied_Materials_Inc._Logo.svg',
       'APPROVED',
       COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'codex:brand-seed-2026-12-23-wikimedia-batch-17'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker = 'AMAT'
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
