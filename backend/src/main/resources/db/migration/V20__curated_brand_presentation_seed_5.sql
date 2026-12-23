INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id,
       e.contract_address,
       e.ticker,
       COALESCE(p.display_name, p.legal_name, e.ticker),
       COALESCE(p.exchange_name, 'Exchange unavailable'),
       COALESCE(p.sector, 'Asset context pending'),
       'JPMorgan Chase & Co. is presented with its Chase consumer brand mark; the security identity remains JPMorgan Chase & Co.',
       'CHASE_FINANCE',
       '/assets/brands/chase.svg',
       JSON_OBJECT('id','chase-blue','primaryColor','#f2f8ff','accentColor','#117aca','backgroundColor','#071a2e','panelColor','rgba(13, 48, 85, 0.86)','borderColor','rgba(17, 122, 202, 0.30)','textColor','#f2f8ff','mutedColor','#aac8e6','contrastMode','DARK'),
       'Latest filing summary is connected separately through SEC Company Facts', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)),
       'VERIFIED', 'SIMPLE_ICONS_CC0',
       'https://github.com/simple-icons/simple-icons/blob/develop/icons/chase.svg',
       'APPROVED', COALESCE(p.observed_at, CURRENT_TIMESTAMP(6)), 'codex:brand-seed-2026-12-23'
FROM catalog_snapshot_entry e
JOIN (SELECT MAX(id) AS id FROM catalog_snapshot) latest ON latest.id = e.snapshot_id
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.ticker = 'JPM'
  AND NOT EXISTS (SELECT 1 FROM asset_presentation existing WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
