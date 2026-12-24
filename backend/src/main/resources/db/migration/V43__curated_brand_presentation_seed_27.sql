-- Zeta Global logo is reproduced from Wikimedia Commons under CC BY-SA 4.0.
-- Attribution source: https://commons.wikimedia.org/wiki/File:Zeta_logoPrimary.svg
INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id, e.contract_address, e.ticker, sm.legal_name,
       COALESCE(p.exchange_name, 'Exchange unavailable'), COALESCE(p.sector, 'Asset context pending'),
       'Zeta Global is shown with the Wikimedia Commons Zeta logo under CC BY-SA 4.0.',
       'GENERIC_MARKET', '/assets/brands/zeta-global.svg',
       JSON_OBJECT('id', 'zeta-global-blue', 'primaryColor', '#17223f', 'accentColor', '#4267d5',
                   'backgroundColor', '#eef2ff', 'panelColor', '#ffffff', 'borderColor', '#9aa9d6',
                   'textColor', '#17223f', 'mutedColor', '#526285', 'contrastMode', 'LIGHT'),
       'Latest filing summary is connected separately through SEC Company Facts', CURRENT_TIMESTAMP(6),
       'VERIFIED', 'WIKIMEDIA_COMMONS_CC_BY_SA_4_0',
       'https://commons.wikimedia.org/wiki/File:Zeta_logoPrimary.svg',
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-24-zeta-global'
FROM catalog_snapshot_entry e
JOIN security_master sm
  ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
LEFT JOIN asset_presentation p
  ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE e.chain_id = 4663
  AND e.contract_address = '0xe674c5c071821f48bb2d12cadb83617eff438f9e'
  AND e.ticker = 'ZETA'
  AND sm.cik = '0001851003'
  AND sm.quality_status = 'VERIFIED'
  AND NOT EXISTS (
      SELECT 1 FROM asset_presentation existing
      WHERE existing.chain_id = e.chain_id
        AND existing.contract_address = e.contract_address
        AND existing.quality_status = 'VERIFIED'
  );
