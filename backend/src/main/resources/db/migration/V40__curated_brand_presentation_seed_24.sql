-- Redwire logo.svg, Commons original SHA-1: 4cd2fce24925155384b35074656812034bbb4aff.
-- Rigetti Computing logo.svg, Commons original SHA-1: 04941b449bef8ab5105fe5adaadf1ca3288032a5.
-- Sunrun logo (2026).svg, Commons original SHA-1: 650843e8067208b793df3787471051642d74c56c.
-- Silicon Motion logo.svg, Commons original SHA-1: 17a6f81736bb77c51c13526924f53e374ed98557.
-- SK Hynix.svg, Commons original SHA-1: 76d791954384a46516a06f5cd958e08f79885dc9.
-- SanDisk 2024 logo.svg, Commons original SHA-1: 1542494ea4ee85883b08015fa4c10f3afe03f46a.
-- SpaceX-Logo.svg, Commons original SHA-1: 76794ebf403f8b17cbdb843c10c3324fa35bfed1.
-- Tsmc-text.svg, Commons original SHA-1: 5d103d1376b06bbc346558d6309d7c92423a6e59.
-- The Trade Desk.svg, Commons original SHA-1: fb11c8d413482a1e8c1eba3aebc7d30bc73ce93d.
-- UMC-Logo.svg, Commons original SHA-1: e2ed724f71acb3c40fa39e24d50a0ae20ba58323.
-- Viasat.svg, Commons original SHA-1: 33a3f4f0bdbdf6e28376dfbe095508ad29a4ec59.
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
       'APPROVED', CURRENT_TIMESTAMP(6), 'codex:brand-seed-2026-12-23-wikimedia-batch-24'
FROM (
    SELECT 'RDW' AS ticker, '0x92ef19e82bd8ff36661de838d5eae7e5cef0effe' AS contract_address,
           '0001819810' AS cik, '/assets/brands/redwire.svg' AS logo_src, 'redwire-light' AS theme_id,
           '#aa1521' AS accent, 'Redwire is shown with its corporate wordmark.' AS summary,
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1131570905' AS source_url
    UNION ALL
    SELECT 'RGTI', '0x284358abc07f9359f19f4b5b4ac91901be2597ba',
           '0001838359', '/assets/brands/rigetti.svg', 'rigetti-light',
           '#253b39', 'Rigetti Computing is shown with its corporate wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1186927489'
    UNION ALL
    SELECT 'RUN', '0x756bc80af765c82da966a788858d65adf14f3793',
           '0001469367', '/assets/brands/sunrun.svg', 'sunrun-light',
           '#181e3a', 'Sunrun is shown with its corporate wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1244417613'
    UNION ALL
    SELECT 'SIMO', '0x77e655e37f4d913fb9540e0d541d824171a60e81',
           '0001329394', '/assets/brands/silicon-motion.svg', 'silicon-motion-light',
           '#0d558a', 'Silicon Motion is shown with its corporate wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1169739780'
    UNION ALL
    SELECT 'SKHY', '0x84cab63bc87912e71ad199ff14a0ba45de68fef8',
           '0002120882', '/assets/brands/sk-hynix.svg', 'sk-hynix-light',
           '#ac1630', 'SK hynix is shown with its corporate wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1310273981'
    UNION ALL
    SELECT 'SNDK', '0xb90a19ff0af67f7779aff50a882a9cff42446400',
           '0002023554', '/assets/brands/sandisk.svg', 'sandisk-light',
           '#bd0600', 'Sandisk is shown with its corporate wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1213366926'
    UNION ALL
    SELECT 'SPCX', '0x4a0e65a3eccec6dbe60ae065f2e7bb85fae35eea',
           '0001181412', '/assets/brands/spacex.svg', 'spacex-light',
           '#005288', 'SpaceX is shown with its corporate wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1253488401'
    UNION ALL
    SELECT 'TSM', '0x58ffe4a942d3885baa22d7520691f611ef09e7aa',
           '0001046179', '/assets/brands/tsmc-wordmark.svg', 'tsmc-wordmark-light',
           '#ad0010', 'TSMC is shown with its corporate wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1126465954'
    UNION ALL
    SELECT 'TTD', '0x0b5fb4031cae9163db10b169ee72685f0edc8545',
           '0001671933', '/assets/brands/the-trade-desk.svg', 'the-trade-desk-light',
           '#005a92', 'The Trade Desk is shown with its corporate wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1223160031'
    UNION ALL
    SELECT 'UMC', '0x0e6e67ba88e7b5d9b67636a215c76779b948de79',
           '0001033767', '/assets/brands/united-microelectronics.svg', 'united-microelectronics-light',
           '#0057a6', 'United Microelectronics Corporation is shown with its corporate wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1303325676'
    UNION ALL
    SELECT 'VSAT', '0x26dcbfb34fc83cabd6990f449674efdc6097ff85',
           '0000797721', '/assets/brands/viasat.svg', 'viasat-light',
           '#134e6a', 'Viasat is shown with its corporate wordmark.',
           'https://commons.wikimedia.org/wiki/Special:PermanentLink/1114811498'
) brand
JOIN catalog_snapshot_entry e ON e.chain_id = 4663 AND e.contract_address = brand.contract_address
    AND e.ticker = brand.ticker AND e.snapshot_id = (SELECT MAX(id) FROM catalog_snapshot)
JOIN security_master sm ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address
    AND sm.cik = brand.cik AND sm.quality_status = 'VERIFIED'
LEFT JOIN company_profile_observation p ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address
WHERE NOT EXISTS (SELECT 1 FROM asset_presentation existing
                  WHERE existing.chain_id = e.chain_id AND existing.contract_address = e.contract_address);
