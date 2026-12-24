const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const root = path.resolve(__dirname, '../..');
const gapsPath = path.join(root, 'docs/project/snapshots/2026-12-24-brand-evidence-gaps.json');
const outputDirectory = path.join(root, 'frontend/public/assets/brands/generated');
const migrationPath = path.join(root, 'backend/src/main/resources/db/migration/V47__generated_asset_marks.sql');
const updateMigrationPath = path.join(root, 'backend/src/main/resources/db/migration/V46__generated_asset_marks.sql');
const reviewer = 'codex:generated-asset-marks-2026-12-24';

const paletteByClass = {
  ETF: { hue: 214, saturation: 76, lightness: 72 },
  AI: { hue: 282, saturation: 78, lightness: 74 },
  ENERGY: { hue: 34, saturation: 88, lightness: 70 },
  HEALTH: { hue: 152, saturation: 62, lightness: 68 },
  SEMICONDUCTOR: { hue: 194, saturation: 82, lightness: 72 },
  SPACE: { hue: 255, saturation: 74, lightness: 76 },
  FINANCE: { hue: 44, saturation: 82, lightness: 70 },
  CONSUMER: { hue: 332, saturation: 78, lightness: 74 },
  INDUSTRIAL: { hue: 17, saturation: 72, lightness: 72 },
  DEFAULT: { hue: 208, saturation: 72, lightness: 72 }
};

const etfTickers = new Set(['BND', 'EWT', 'EWY', 'GDX', 'GLD', 'INDA', 'QQQ', 'SCHD', 'SGOV', 'SHY', 'SLV', 'SMH', 'SOXX', 'SPMO', 'SPY', 'TTEQ', 'USO', 'VTI', 'XLK']);
const aiTickers = new Set(['ABCL', 'AUR', 'INFQ', 'INOD', 'NBIS', 'POET', 'QUBT', 'RCAT', 'SOUN', 'XNDU']);
const energyTickers = new Set(['APLD', 'CLSK', 'FLNC', 'IREN', 'NNE', 'OKLO', 'PR', 'SMR', 'TE', 'USAR', 'WULF']);
const healthTickers = new Set(['ABCL', 'CELH', 'IBRX', 'MOD', 'SLS']);
const semiconductorTickers = new Set(['AAOI', 'AEHR', 'ALAB', 'AXTI', 'CIEN', 'CLS', 'CRDO', 'INFQ', 'NVTS', 'POET', 'POWL', 'VICR']);
const spaceTickers = new Set(['AVAV', 'FLY', 'JOBY', 'KTOS', 'LUNR', 'RCAT', 'USAR', 'XNDU']);
const financeTickers = new Set(['BULL', 'FUTU', 'GLXY', 'P', 'PENG', 'WYFI']);
const consumerTickers = new Set(['CCL', 'CVNA', 'ELF', 'FUTU', 'P', 'PENG']);
const industrialTickers = new Set(['APLD', 'AVAV', 'CCL', 'FLY', 'JOBY', 'KTOS', 'PWR', 'VICR']);

function readAssets() {
  const document = JSON.parse(fs.readFileSync(gapsPath, 'utf8'));
  if (!Array.isArray(document.assets) || document.assets.length === 0) {
    throw new Error('The brand gap snapshot has no assets.');
  }
  return document.assets;
}

function escapeSql(value) {
  return String(value).replaceAll('\\', '\\\\').replaceAll("'", "''");
}

function hashNumber(value) {
  const digest = crypto.createHash('sha256').update(value).digest();
  return digest.readUInt32BE(0);
}

function classify(ticker) {
  if (etfTickers.has(ticker)) return 'ETF';
  if (healthTickers.has(ticker)) return 'HEALTH';
  if (semiconductorTickers.has(ticker)) return 'SEMICONDUCTOR';
  if (spaceTickers.has(ticker)) return 'SPACE';
  if (energyTickers.has(ticker)) return 'ENERGY';
  if (financeTickers.has(ticker)) return 'FINANCE';
  if (consumerTickers.has(ticker)) return 'CONSUMER';
  if (industrialTickers.has(ticker)) return 'INDUSTRIAL';
  if (aiTickers.has(ticker)) return 'AI';
  return 'DEFAULT';
}

function colorFor(ticker, offset, lightness) {
  const base = hashNumber(`${ticker}:${offset}`);
  const hue = base % 360;
  const saturation = 68 + (base % 19);
  return hslToHex(hue, saturation, lightness);
}

function hslToHex(hue, saturation, lightness) {
  const s = saturation / 100;
  const l = lightness / 100;
  const chroma = (1 - Math.abs(2 * l - 1)) * s;
  const segment = hue / 60;
  const x = chroma * (1 - Math.abs((segment % 2) - 1));
  const match = l - chroma / 2;
  let red = 0;
  let green = 0;
  let blue = 0;
  if (segment < 1) [red, green, blue] = [chroma, x, 0];
  else if (segment < 2) [red, green, blue] = [x, chroma, 0];
  else if (segment < 3) [red, green, blue] = [0, chroma, x];
  else if (segment < 4) [red, green, blue] = [0, x, chroma];
  else if (segment < 5) [red, green, blue] = [x, 0, chroma];
  else [red, green, blue] = [chroma, 0, x];
  return `#${[red, green, blue].map((value) => Math.round((value + match) * 255).toString(16).padStart(2, '0')).join('')}`;
}

function themeFor(ticker) {
  const category = classify(ticker);
  const palette = paletteByClass[category];
  const drift = hashNumber(`${ticker}:hue`) % 28 - 14;
  const hue = (palette.hue + drift + 360) % 360;
  const primaryColor = hslToHex(hue, palette.saturation, palette.lightness);
  const accentColor = hslToHex((hue + 28) % 360, Math.min(92, palette.saturation + 8), 78);
  const backgroundColor = hslToHex(hue, 42, 10);
  const panelColor = `hsla(${hue}, 36%, 16%, 0.86)`;
  const borderColor = `hsla(${hue}, 72%, 72%, 0.28)`;
  const textColor = hslToHex(hue, 18, 96);
  const mutedColor = hslToHex(hue, 24, 72);
  return {
    id: `generated-${ticker.toLowerCase()}`,
    primaryColor,
    accentColor,
    backgroundColor,
    panelColor,
    borderColor,
    textColor,
    mutedColor,
    contrastMode: 'DARK'
  };
}

function svgFor(ticker, companyName, theme) {
  const safeTicker = ticker.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
  const safeName = companyName.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
  const secondary = colorFor(ticker, 'secondary', 62);
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 160 160" role="img" aria-labelledby="title desc">
  <title id="title">${safeTicker} market mark</title>
  <desc id="desc">Generated StockTokenDesk mark for ${safeName}</desc>
  <defs>
    <linearGradient id="g" x1="0" x2="1" y1="0" y2="1">
      <stop offset="0" stop-color="${theme.primaryColor}"/>
      <stop offset="1" stop-color="${secondary}"/>
    </linearGradient>
    <filter id="glow" x="-40%" y="-40%" width="180%" height="180%">
      <feGaussianBlur stdDeviation="4" result="blur"/>
      <feMerge><feMergeNode in="blur"/><feMergeNode in="SourceGraphic"/></feMerge>
    </filter>
  </defs>
  <rect width="160" height="160" rx="36" fill="${theme.backgroundColor}"/>
  <path d="M20 118C46 42 84 28 140 48" fill="none" stroke="url(#g)" stroke-width="7" stroke-linecap="round" opacity=".88"/>
  <path d="M26 132C54 78 96 67 140 82" fill="none" stroke="${theme.accentColor}" stroke-width="2" stroke-linecap="round" opacity=".62"/>
  <circle cx="42" cy="54" r="13" fill="${theme.accentColor}" opacity=".25" filter="url(#glow)"/>
  <circle cx="42" cy="54" r="5" fill="${theme.accentColor}"/>
  <text x="80" y="98" fill="${theme.textColor}" font-family="Inter, Arial, sans-serif" font-size="${ticker.length > 3 ? 28 : 34}" font-weight="800" letter-spacing="1" text-anchor="middle">${safeTicker}</text>
  <rect x="36" y="112" width="88" height="3" rx="2" fill="url(#g)" opacity=".9"/>
</svg>
`;
}

function updateMigrationFor(assets) {
  const lines = [
    '-- Generated ticker marks are internal visual fallbacks, not issuer logos.',
    '-- This migration updates rows that already exist. V47 creates missing rows.',
    'UPDATE asset_presentation',
    'SET logo_src = CASE contract_address'
  ];
  for (const asset of assets) {
    lines.push(`    WHEN '${escapeSql(asset.contractAddress.toLowerCase())}' THEN '/assets/brands/generated/${escapeSql(asset.ticker.toLowerCase())}.svg'`);
  }
  lines.push('    ELSE logo_src END,');
  lines.push("    motif = 'GENERATED_MARK',");
  lines.push('    theme_json = CASE contract_address');
  for (const asset of assets) {
    lines.push(`    WHEN '${escapeSql(asset.contractAddress.toLowerCase())}' THEN '${escapeSql(JSON.stringify(themeFor(asset.ticker)))}'`);
  }
  lines.push('    ELSE theme_json END,');
  lines.push("    source_name = 'STOCKTOKENDESK_GENERATED_MARK', source_url = NULL,");
  lines.push("    review_status = 'APPROVED', reviewed_at = CURRENT_TIMESTAMP(6),");
  lines.push(`    reviewed_by = '${reviewer}'`);
  lines.push('WHERE chain_id = 4663');
  lines.push(`  AND contract_address IN (${assets.map((asset) => `'${escapeSql(asset.contractAddress.toLowerCase())}'`).join(', ')});`);
  lines.push('');
  return `${lines.join('\n')}\n`;
}

function migrationFor(assets) {
  const lines = [
    '-- Generated ticker marks are internal visual fallbacks, not issuer logos.',
    '-- This migration creates or refreshes the presentation row for every asset in the batch.',
    'INSERT INTO asset_presentation',
    '(chain_id, contract_address, ticker, company_name, exchange_name, sector, summary, motif, logo_src, theme_json,',
    ' filing_label, observed_at, quality_status, source_name, source_url, review_status, reviewed_at, reviewed_by)',
    'SELECT e.chain_id, e.contract_address, e.ticker, sm.legal_name,',
    "       COALESCE(p.exchange_name, 'Exchange unavailable'), COALESCE(p.sector, 'Asset context pending'),",
    "       CONCAT('StockTokenDesk generated visual mark for ', e.ticker, '.'), 'GENERATED_MARK',",
    '       CASE e.contract_address'
  ];
  for (const asset of assets) {
    lines.push(`           WHEN '${escapeSql(asset.contractAddress.toLowerCase())}' THEN '/assets/brands/generated/${escapeSql(asset.ticker.toLowerCase())}.svg'`);
  }
  lines.push('           ELSE NULL END,');
  lines.push('       CASE e.contract_address');
  for (const asset of assets) {
    const theme = themeFor(asset.ticker);
    lines.push(`           WHEN '${escapeSql(asset.contractAddress.toLowerCase())}' THEN '${escapeSql(JSON.stringify(theme))}'`);
  }
  lines.push('           ELSE JSON_OBJECT() END,');
  lines.push("       'Latest filing data is not connected', CURRENT_TIMESTAMP(6), 'FALLBACK',");
  lines.push("       'STOCKTOKENDESK_GENERATED_MARK', NULL, 'APPROVED', CURRENT_TIMESTAMP(6),");
  lines.push(`       '${reviewer}'`);
  lines.push('FROM catalog_snapshot_entry e');
  lines.push('JOIN security_master sm');
  lines.push('  ON sm.chain_id = e.chain_id AND sm.contract_address = e.contract_address');
  lines.push('LEFT JOIN company_profile_observation p');
  lines.push('  ON p.chain_id = e.chain_id AND p.contract_address = e.contract_address');
  lines.push('WHERE e.snapshot_id = (SELECT MAX(id) FROM catalog_snapshot)');
  lines.push('  AND e.chain_id = 4663');
  lines.push(`  AND e.contract_address IN (${assets.map((asset) => `'${escapeSql(asset.contractAddress.toLowerCase())}'`).join(', ')});`);
  lines.push('');
  lines.push('INSERT INTO asset_presentation_review_event');
  lines.push('(chain_id, contract_address, previous_status, next_status, reviewer, reason, occurred_at)');
  lines.push("SELECT ap.chain_id, ap.contract_address, NULL, 'APPROVED',");
  lines.push(`       '${reviewer}', 'Published an internal generated ticker mark for MVP presentation.', CURRENT_TIMESTAMP(6)`);
  lines.push('FROM asset_presentation ap');
  lines.push("WHERE ap.chain_id = 4663 AND ap.source_name = 'STOCKTOKENDESK_GENERATED_MARK'");
  lines.push('  AND NOT EXISTS (');
  lines.push('      SELECT 1 FROM asset_presentation_review_event event');
  lines.push('      WHERE event.chain_id = ap.chain_id AND event.contract_address = ap.contract_address');
  lines.push('  );');
  lines.push('');
  return `${lines.join('\n')}\n`.replaceAll('\\n', '\n');
}

function main() {
  const assets = readAssets();
  fs.mkdirSync(outputDirectory, { recursive: true });
  for (const asset of assets) {
    const theme = themeFor(asset.ticker);
    const filePath = path.join(outputDirectory, `${asset.ticker.toLowerCase()}.svg`);
    fs.writeFileSync(filePath, svgFor(asset.ticker, asset.companyName || asset.ticker, theme));
  }
  fs.writeFileSync(updateMigrationPath, updateMigrationFor(assets));
  fs.writeFileSync(migrationPath, migrationFor(assets));
  console.log(`Generated ${assets.length} ticker marks in ${path.relative(root, outputDirectory)}.`);
  console.log(`Generated migration ${path.relative(root, migrationPath)}.`);
}

main();
