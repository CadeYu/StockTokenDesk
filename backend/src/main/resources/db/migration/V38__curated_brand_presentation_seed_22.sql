-- Advanced Energy.svg, Commons SHA-1: 320b8056d8925a9e92a19eab1faf74f69372f88d.
-- Ambarella Logo.svg, Commons SHA-1: d60d686385455f577f27ace219366c8151122590.
-- AMC Theatres logo (2).svg, Commons SHA-1: e9465c1a03e3386f0f944caa79353c87c9733afa.
-- Amkor Technology logo (B).svg, Commons SHA-1: a6e944a72b34ab7d7e231af9231f675ccc184b81.
-- AppLovin logo.png, Commons SHA-1: 3431a25311d47655c789e44b41a35e9b1547b916.
-- AST SpaceMobile logo.svg, Commons SHA-1: 2be8dae9a715387de863891ac7920fecf576eb86.
-- AXON Company logo.svg, Commons SHA-1: 6193a403c948f7522b8a7f3bb2d3b1d9b0d6770c.
-- CoreWeave logo.svg, Commons SHA-1: 73ae21364543c2a787f6fad641586471d0b2acdd.
-- The Walt Disney Company Logo.svg, Commons SHA-1: 8297a89e3997655551a09ff4aef25f212eb688ba.
-- Fiserv logo.svg, Commons SHA-1: 0843549af7bfd2efa61b5d2fee70169a6b1e6471.
INSERT INTO asset_presentation
(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,
 filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)
SELECT e.chain_id, e.contract_address, e.ticker, sm.legal_name,
       COALESCE(p.exchange_name, 'Exchange unavailable'), COALESCE(p.sector, 'Asset context pending'),
       brand.summary, 'GENERIC_MARKET', brand.logo_src,
       JSON_OBJECT('id', brand.theme_id, 'primaryColor', '#142a40', 'accentColor', brand.accent,
                   'backgroundColor', '#f1f6fa', 'panelColor', '#ffffff', 'borderColor', '#8294a4',
                   'textColor', '#162838', 'mutedColor', '#43596a', 'contrastMode', 'LIGHT'),
       'Latest filing summary is connected separately through SEC Company Facts',
       CURRENT_TIMESTAMP(6), 'VERIFIED', 'WIKIMEDIA_COMMONS_PUBLIC_DOMAIN', brand.source_url,
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-23-wikimedia-batch-22'
FROM (
    SELECT 'AEIS' AS ticker, '0xfaf9cb261b5fcc1f404bb10cd39c5c6c1974e612' AS contract_address,
           '0000927003' AS cik, '/assets/brands/advanced-energy.svg' AS logo_src, 'advanced-energy-light' AS theme_id,
           '#883819' AS accent, 'Advanced Energy Industries is shown with its corporate logo.' AS summary,
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1319361302' AS source_url
    UNION ALL
    SELECT 'AMBA', '0x99d9d8663545151603863c5acbd6fc3218899009',
           '0001280263', '/assets/brands/ambarella.svg', 'ambarella-light',
           '#174989', 'Ambarella is shown with its corporate logo.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1014067949'
    UNION ALL
    SELECT 'AMC', '0x05a3d1cd21d0c88145e82600e62e7e496e0f222b',
           '0001411579', '/assets/brands/amc-theatres.svg', 'amc-theatres-light',
           '#ac1028', 'AMC Entertainment Holdings is shown with the logo of its AMC Theatres brand.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1247437118'
    UNION ALL
    SELECT 'AMKR', '0xdd356aa38f40a7b7076755ac854b6fbb1f0d305b',
           '0001047127', '/assets/brands/amkor.svg', 'amkor-light',
           '#153e70', 'Amkor Technology is shown with its corporate logo.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1052646310'
    UNION ALL
    SELECT 'APP', '0xa249baf1063af884807c1e1400aef7784836917e',
           '0001751008', '/assets/brands/applovin.png', 'applovin-light',
           '#17334f', 'AppLovin is shown with its corporate logo.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1056403149'
    UNION ALL
    SELECT 'ASTS', '0x1af6446f07eb1d97c546afc8c9544cbdf3ad5137',
           '0001780312', '/assets/brands/ast-spacemobile.svg', 'ast-spacemobile-light',
           '#273854', 'AST SpaceMobile is shown with its corporate logo.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1050853967'
    UNION ALL
    SELECT 'AXON', '0xc27dbd474af5181c5a8777903690d8d262d12648',
           '0001069183', '/assets/brands/axon-enterprise.svg', 'axon-enterprise-light',
           '#343839', 'Axon Enterprise is shown with its corporate logo.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1117290899'
    UNION ALL
    SELECT 'CRWV', '0x5f10a1c971b69e47e059e1dc91901b59b3fb49c3',
           '0001769628', '/assets/brands/coreweave.svg', 'coreweave-light',
           '#243c77', 'CoreWeave is shown with its corporate logo.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1288227212'
    UNION ALL
    SELECT 'DIS', '0x501b1b3b79750313ad2c4cccd08586c4c17d7283',
           '0001744489', '/assets/brands/walt-disney-company.svg', 'walt-disney-company-light',
           '#22252a', 'The Walt Disney Company is shown with its corporate logo.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1314369722'
    UNION ALL
    SELECT 'FISV', '0x9ece29a4a2397c0a35fb5fa8ee2b9509130a98cc',
           '0000798354', '/assets/brands/fiserv.svg', 'fiserv-light',
           '#943600', 'Fiserv is shown with its corporate logo.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1253615484'
) brand
JOIN catalog_snapshot_entry e ON e.chain_id = 4663 AND e.contract_address = brand.contract_address
    AND e.ticker = brand.ticker AND e.snapshot_id = (SELECT MAX(id) FROM catalog_snapshot)
JOIN security_master sm ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
    AND sm.cik = brand.cik AND sm.quality_status = 'VERIFIED'
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
