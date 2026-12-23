UPDATE asset_presentation
SET logo_src = CASE ticker
        WHEN 'AAPL' THEN '/assets/brands/apple.svg'
        WHEN 'RBLX' THEN '/assets/brands/roblox.svg'
        WHEN 'TTWO' THEN '/assets/brands/taketwointeractivesoftware.svg'
    END,
    source_name = 'SIMPLE_ICONS_CC0',
    source_url = CASE ticker
        WHEN 'AAPL' THEN 'https://github.com/simple-icons/simple-icons/blob/develop/icons/apple.svg'
        WHEN 'RBLX' THEN 'https://github.com/simple-icons/simple-icons/blob/develop/icons/roblox.svg'
        WHEN 'TTWO' THEN 'https://github.com/simple-icons/simple-icons/blob/develop/icons/taketwointeractivesoftware.svg'
    END,
    reviewed_at = COALESCE(reviewed_at, CURRENT_TIMESTAMP(6)),
    reviewed_by = COALESCE(reviewed_by, 'codex:brand-seed-2026-12-23')
WHERE ticker IN ('AAPL', 'RBLX', 'TTWO')
  AND review_status = 'APPROVED';
