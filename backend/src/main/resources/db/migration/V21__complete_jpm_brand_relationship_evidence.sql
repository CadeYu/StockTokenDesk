UPDATE asset_presentation
SET source_name = 'JPMC_OFFICIAL_BRAND+SIMPLE_ICONS_CC0',
    source_url = 'https://www.jpmorganchase.com/about',
    summary = 'JPMorgan Chase & Co. is presented with its Chase consumer brand mark. JPMorganChase official company information identifies J.P. Morgan and Chase as its brands; the security identity remains JPMorgan Chase & Co.',
    reviewed_at = CURRENT_TIMESTAMP(6),
    reviewed_by = 'codex:brand-seed-2026-12-23-official-review'
WHERE chain_id = 4663
  AND ticker = 'JPM'
  AND logo_src = '/assets/brands/chase.svg'
  AND review_status = 'APPROVED';
