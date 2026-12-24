const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '../..');
const snapshotPath = path.join(root, 'docs/project/snapshots/2026-12-24-brand-evidence-gaps.json');
const markDirectory = path.join(root, 'frontend/public/assets/brands/generated');
const migrationPath = path.join(root, 'backend/src/main/resources/db/migration/V47__generated_asset_marks.sql');
const assets = JSON.parse(fs.readFileSync(snapshotPath, 'utf8')).assets;
const migration = fs.readFileSync(migrationPath, 'utf8');
const missing = [];

for (const asset of assets) {
  const fileName = `${asset.ticker.toLowerCase()}.svg`;
  if (!fs.existsSync(path.join(markDirectory, fileName))) missing.push(`${asset.ticker}:file`);
  if (!migration.includes(`/assets/brands/generated/${fileName}`)) missing.push(`${asset.ticker}:migration`);
}

if (missing.length > 0) {
  throw new Error(`Generated asset mark verification failed: ${missing.join(', ')}`);
}

console.log(`Verified ${assets.length} generated asset marks.`);
