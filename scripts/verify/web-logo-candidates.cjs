const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '../..');
const reportPath = path.join(root, 'docs/project/snapshots/2026-12-24-logo-web-review.json');
const resourceDirectory = path.join(root, 'frontend/public/assets/brands/web-review');
const migrationPath = path.join(root, 'backend/src/main/resources/db/migration/V48__publish_web_logo_candidates.sql');

const report = JSON.parse(fs.readFileSync(reportPath, 'utf8'));
const migration = fs.readFileSync(migrationPath, 'utf8');
const missing = [];

function extensionFor(asset) {
  const contentType = String(asset.contentType || '').toLowerCase();
  if (contentType.includes('svg')) return 'svg';
  if (contentType.includes('png')) return 'png';
  if (contentType.includes('jpeg') || contentType.includes('jpg')) return 'jpg';
  if (contentType.includes('webp')) return 'webp';
  if (contentType.includes('avif')) return 'avif';
  return path.extname(asset.downloadedPath).slice(1).toLowerCase();
}

for (const asset of report.assets) {
  const extension = extensionFor(asset);
  const fileName = `${asset.ticker.toLowerCase()}.${extension}`;
  if (!fs.existsSync(path.join(resourceDirectory, fileName))) {
    missing.push(`${asset.ticker}:file`);
  }
  if (!migration.includes(`/assets/brands/web-review/${fileName}`)) {
    missing.push(`${asset.ticker}:migration`);
  }
}

if (report.reviewCounts.CANDIDATE_FOUND !== report.totalAssets
    || report.reviewCounts.NEEDS_MANUAL_REVIEW
    || report.reviewCounts.NO_CANDIDATE
    || missing.length > 0) {
  throw new Error(`Web logo verification failed: ${missing.join(', ') || 'report contains incomplete candidates'}`);
}

console.log(`Verified ${report.totalAssets} web logo candidates.`);
