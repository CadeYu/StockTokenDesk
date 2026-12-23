const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '../..');
const migrationPath = path.join(root, 'backend/src/main/resources/db/migration/V20__curated_brand_presentation_seed_5.sql');
const logoPath = path.join(root, 'frontend/public/assets/brands/chase.svg');
const migration = fs.readFileSync(migrationPath, 'utf8');

const checks = [
  ['migration exists', migration.includes("WHERE e.ticker = 'JPM'")],
  ['migration is idempotent', migration.includes('NOT EXISTS (SELECT 1 FROM asset_presentation existing')],
  ['token identity is not replaced by brand name', migration.includes('COALESCE(p.display_name, p.legal_name, e.ticker)')],
  ['source is traceable', migration.includes('SIMPLE_ICONS_CC0') && migration.includes('chase.svg')],
  ['local logo exists', fs.existsSync(logoPath)],
  ['local logo is SVG', fs.existsSync(logoPath) && fs.readFileSync(logoPath, 'utf8').includes('<svg')]
];

const failed = checks.filter(([, passed]) => !passed);
console.log(JSON.stringify({
  batch: 'F16.7A-20',
  assets: ['JPM'],
  checks: Object.fromEntries(checks),
  passed: failed.length === 0,
  failed: failed.map(([name]) => name)
}, null, 2));
if (failed.length > 0) process.exitCode = 1;
