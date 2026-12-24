-- Clover Health logo is reproduced from Wikimedia Commons under CC BY-SA 4.0.
-- Attribution source: https://commons.wikimedia.org/wiki/File:Clover_Logo_Green_RGB.jpg
-- The official issuer identity is independently verified by the matched SEC CIK.
INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id, e.contract_address, e.ticker, sm.legal_name,
       COALESCE(p.exchange_name, 'Exchange unavailable'), COALESCE(p.sector, 'Asset context pending'),
       'Clover Health is shown with the Wikimedia Commons Clover mark under CC BY-SA 4.0.',
       'GENERIC_MARKET', '/assets/brands/clover-health.jpg',
       JSON_OBJECT('id', 'clover-health-green', 'primaryColor', '#2f9e44', 'accentColor', '#8bd450',
                   'backgroundColor', '#f2fbec', 'panelColor', '#ffffff', 'borderColor', '#a8d98c',
                   'textColor', '#1d3b24', 'mutedColor', '#55735b', 'contrastMode', 'LIGHT'),
       'Latest filing summary is connected separately through SEC Company Facts', CURRENT_TIMESTAMP(6),
       'VERIFIED', 'WIKIMEDIA_COMMONS_CC_BY_SA_4_0',
       'https://commons.wikimedia.org/wiki/File:Clover_Logo_Green_RGB.jpg',
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-24-clover-health'
FROM catalog_snapshot_entry e
JOIN security_master sm
  ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
LEFT JOIN company_profile_observation p
  ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.chain_id = 4663
  AND e.contract_address = '0x62200915e7deab1ec7f79fb246dadbb80eacddd0'
  AND e.ticker = 'CLOV'
  AND sm.cik = '0001801170'
  AND sm.quality_status = 'VERIFIED'
  AND NOT EXISTS (
      SELECT 1 FROM asset_presentation existing
      WHERE existing.chain_id = e.chain_id
        AND existing.contract_address = e.contract_address
        AND existing.quality_status = 'VERIFIED'
  );
