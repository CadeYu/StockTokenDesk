-- Zscaler logo is reproduced from Wikimedia Commons as a public-domain PNG.
-- Source: https://commons.wikimedia.org/wiki/File:Zscaler_logo.png
-- SHA-256: 9f59d173be66e60cc0e4c18bb1929d412073eb65466ad6432e1fbdb766d74ddf
INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id, e.contract_address, e.ticker, sm.legal_name,
       COALESCE(p.exchange_name, 'Exchange unavailable'), COALESCE(p.sector, 'Asset context pending'),
       'Zscaler is shown with the Wikimedia Commons public-domain Zscaler mark.',
       'GENERIC_MARKET', '/assets/brands/zscaler.png',
       JSON_OBJECT('id', 'zscaler-blue', 'primaryColor', '#071e3d', 'accentColor', '#0099ff',
                   'backgroundColor', '#eaf5ff', 'panelColor', '#ffffff', 'borderColor', '#91b8d8',
                   'textColor', '#071e3d', 'mutedColor', '#4a6680', 'contrastMode', 'LIGHT'),
       'Latest filing summary is connected separately through SEC Company Facts', CURRENT_TIMESTAMP(6),
       'VERIFIED', 'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN',
       'https://commons.wikimedia.org/wiki/File:Zscaler_logo.png',
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-24-zscaler'
FROM catalog_snapshot_entry e
JOIN security_master sm
  ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
LEFT JOIN asset_presentation p
  ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.chain_id = 4663
  AND e.contract_address = '0x7dc013eb55e436f30d7ed1afe4e36d6e45e3c3f7'
  AND e.ticker = 'ZS'
  AND sm.cik = '0001713683'
  AND sm.quality_status = 'VERIFIED'
  AND NOT EXISTS (
      SELECT 1 FROM asset_presentation existing
      WHERE existing.chain_id = e.chain_id
        AND existing.contract_address = e.contract_address
        AND existing.quality_status = 'VERIFIED'
  );
