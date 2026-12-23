-- GE Vernova logo.svg, Commons SHA-1: e1d51e9bd95e9a72a97306a01cd465db5d1a0089.
-- Hims logo (2026).svg, Commons SHA-1: c63cc149f8ec266933b5beea858050afcf48969c.
-- IonQ corp logo.svg, Commons SHA-1: 79b40abd54f4bd41d3ef71214a82f014eaed128c.
-- Lumentum logo dark 2015.svg, Commons SHA-1: 587f3d097403844bae33ab92e15efb77294df3ab.
-- Eli Lilly and Company.svg, Commons SHA-1: 7fd8c5207819250acaf414de6d77d3b84bc85bcb.
-- Monolithic Power Systems Logo.svg, Commons SHA-1: c3c1d0e5ea96224c744efee16b15b29a619e9606.
-- Marvell Logo.svg, Commons SHA-1: 4496241372421224eca0b69d959a61426f4c6e35.
-- MACOM logo.svg, Commons SHA-1: f94d0f1d63e79f44ccac2e83742dd5ff9f1a281b.
-- MaxLinear logo.svg, Commons SHA-1: 709dadb849683c440c2759b243b16fb3b9d93ac4.
-- Navan, Inc. Logo.svg, Commons SHA-1: 82a307dedaccec0f32ca6d2f3ba451c8d6418c94.
-- Nubank logo 2021.svg, Commons SHA-1: c2e4fc8610ec78645cac69913475d208c5a2c2e8.
-- Onsemi logo 2021.svg, Commons SHA-1: 6fc0245eced7f5d2c7756c2a7653df8b48bf8662.
-- Onto Innovation logo.svg, Commons SHA-1: 818ec9cf8200ae95cd9df98d6645bb6234bdc776.
-- Ouster Logo.png, Commons SHA-1: 3ebb607f1db408b9b03b6ab7a5e319b6f13eb607.
-- D-Wave Systems logo.svg, Commons SHA-1: f35d1a102ca402095764e86066572b3d3e52c0c2.
-- HIMS brand relationship: https://news.hims.com/
-- NU brand relationship: https://international.nubank.com.br/company/
-- QBTS brand relationship: https://www.dwavequantum.com/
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
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-23-wikimedia-batch-23'
FROM (
    SELECT 'GEV' AS ticker, '0x94b8aae43a1ccc08aa64b7d1f29b4d920af4a0c9' AS contract_address, '0001996810' AS cik,
           '/assets/brands/ge-vernova.svg' AS logo_src, 'ge-vernova-light' AS theme_id, '#005e60' AS accent,
           'GE Vernova is shown with its corporate logo.' AS summary, 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1264759415' AS source_url
    UNION ALL
    SELECT 'HIMS', '0xccee82fe024c36fa15e1005ede3e9e4787e23d09', '0001773751',
           '/assets/brands/hims.svg', 'hims-light', '#252525',
           'Hims & Hers Health is shown with the wordmark of its Hims consumer brand.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1298769991'
    UNION ALL
    SELECT 'IONQ', '0x558378e000d634a36593e338ebacdd6207640efe', '0001824920',
           '/assets/brands/ionq.svg', 'ionq-light', '#963910',
           'IonQ is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/932349961'
    UNION ALL
    SELECT 'LITE', '0x8ef20885f94e3d9bc7eb3080279188bd5ed7c08c', '0001633978',
           '/assets/brands/lumentum.svg', 'lumentum-light', '#414042',
           'Lumentum is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1236694340'
    UNION ALL
    SELECT 'LLY', '0x8005d266423c7ea827372c9c864491e5786600ea', '0000059478',
           '/assets/brands/eli-lilly.svg', 'eli-lilly-light', '#ae2017',
           'Eli Lilly and Company is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1227695407'
    UNION ALL
    SELECT 'MPWR', '0x52d50d0280ad1054b43f052bd70a49a212a1b128', '0001280452',
           '/assets/brands/monolithic-power-systems.svg', 'monolithic-power-systems-light', '#193dbd',
           'Monolithic Power Systems is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1115363339'
    UNION ALL
    SELECT 'MRVL', '0x62fd0668e10d8b72339be2dcf7643001688ff13b', '0001835632',
           '/assets/brands/marvell.svg', 'marvell-light', '#222222',
           'Marvell Technology is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1302215467'
    UNION ALL
    SELECT 'MTSI', '0xc93f4d80e268ab922e871bd169156c3cc41894e6', '0001493594',
           '/assets/brands/macom.svg', 'macom-light', '#005a84',
           'MACOM Technology Solutions is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1214908645'
    UNION ALL
    SELECT 'MXL', '0x48961813349333209994750ffa89b3c5c22ec969', '0001288469',
           '/assets/brands/maxlinear.svg', 'maxlinear-light', '#a6171d',
           'MaxLinear is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1128709500'
    UNION ALL
    SELECT 'NAVN', '0xf7181b63fdb858558a74ba96bc42732684cd7965', '0001639723',
           '/assets/brands/navan.svg', 'navan-light', '#222222',
           'Navan is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1252378663'
    UNION ALL
    SELECT 'NU', '0x408c14038a04f7bd235329e26d2bf569ee20e250', '0001691493',
           '/assets/brands/nubank.svg', 'nubank-light', '#690da8',
           'Nu Holdings is shown with the Nubank brand mark.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1184491734'
    UNION ALL
    SELECT 'ON', '0xbbd09f72b025360fee5c928053dca6248d35be54', '0001097864',
           '/assets/brands/onsemi.svg', 'onsemi-light', '#3a4d54',
           'ON Semiconductor is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1117299525'
    UNION ALL
    SELECT 'ONTO', '0x8ff63eaeee3fe54ba450c4f5538064ec5a893aef', '0000704532',
           '/assets/brands/onto-innovation.svg', 'onto-innovation-light', '#a90023',
           'Onto Innovation is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/915865717'
    UNION ALL
    SELECT 'OUST', '0x40e7a279850e443f582059ae5dc1c3b6563e6395', '0001816581',
           '/assets/brands/ouster.png', 'ouster-light', '#242424',
           'Ouster is shown with its corporate logo.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1225210818'
    UNION ALL
    SELECT 'QBTS', '0xc583c60aef9dc401da72cec1b404743a93cea1cc', '0001907982',
           '/assets/brands/d-wave.svg', 'd-wave-light', '#1d2329',
           'D-Wave Quantum is shown with the D-Wave Systems wordmark.', 'https://commons.wikimedia.org/wiki/Special:PermanentLink/1114080302'
) brand
JOIN catalog_snapshot_entry e ON e.chain_id = 4663 AND e.contract_address = brand.contract_address
    AND e.ticker = brand.ticker AND e.snapshot_id = (SELECT MAX(id) FROM catalog_snapshot)
JOIN security_master sm ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
    AND sm.cik = brand.cik AND sm.quality_status = 'VERIFIED'
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
