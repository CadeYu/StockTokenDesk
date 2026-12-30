const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '../..');
const reportPath = path.join(root, 'docs/project/snapshots/2026-12-24-logo-web-review.json');
const outputDirectory = path.join(root, 'frontend/public/assets/brands/web-review');
const migrationPath = path.join(root, 'backend/src/main/resources/db/migration/V48__publish_web_logo_candidates.sql');
const reviewer = 'codex:web-logo-review-2026-12-24';
const sourceName = 'STOCKTOKENDESK_WEB_LOGO_REVIEW';

function escapeSql(value) {
  return String(value).replaceAll('\\', '\\\\').replaceAll("'", "''");
}

function extensionFor(asset) {
  const contentType = String(asset.contentType || '').toLowerCase();
  if (contentType.includes('svg')) return 'svg';
  if (contentType.includes('png')) return 'png';
  if (contentType.includes('jpeg') || contentType.includes('jpg')) return 'jpg';
  if (contentType.includes('webp')) return 'webp';
  if (contentType.includes('avif')) return 'avif';
  const match = asset.downloadedPath.match(/\.(svg|png|jpe?g|webp|avif)$/i);
  return match ? match[1].toLowerCase().replace('jpeg', 'jpg') : 'bin';
}

function readReport() {
  const report = JSON.parse(fs.readFileSync(reportPath, 'utf8'));
  if (!Array.isArray(report.assets)) throw new Error('Logo review report has no assets.');
  return report;
}

function main() {
  const report = readReport();
  fs.mkdirSync(outputDirectory, { recursive: true });

  const selected = report.assets.filter((asset) => asset.reviewStatus === 'CANDIDATE_FOUND');
  if (selected.length === 0) throw new Error('No reviewed logo candidates are ready to publish.');

  const statements = [
    '-- Web logo candidates downloaded from company, fund sponsor, or Google favicon pages.',
    '-- This migration publishes only candidates marked CANDIDATE_FOUND by the review report.',
    '-- These resources are presentation assets and are not asserted to be issuer-authorized logos.',
    ''
  ];

  for (const asset of selected) {
    const sourceFile = path.join(root, asset.downloadedPath);
    const extension = extensionFor(asset);
    const destinationName = `${asset.ticker.toLowerCase()}.${extension}`;
    const destination = path.join(outputDirectory, destinationName);
    fs.copyFileSync(sourceFile, destination);

    const logoSrc = `/assets/brands/web-review/${destinationName}`;
    const address = asset.contractAddress;
    statements.push(
      `UPDATE asset_presentation SET logo_src = '${escapeSql(logoSrc)}', motif = 'WEB_LOGO', quality_status = 'VERIFIED', source_name = '${sourceName}', source_url = '${escapeSql(asset.candidateUrl)}', review_status = 'APPROVED', reviewed_at = CURRENT_TIMESTAMP(6), reviewed_by = '${reviewer}' WHERE chain_id = 4663 AND contract_address = '${escapeSql(address)}';`
    );
  }

  statements.push('');
  statements.push('-- Keep an immutable review event for each published presentation resource.');
  statements.push('INSERT INTO asset_presentation_review_event');
  statements.push('(chain_id, contract_address, previous_status, next_status, reviewer, reason, occurred_at)');
  statements.push('SELECT ap.chain_id, ap.contract_address, NULL, \'APPROVED\',');
  statements.push(`       '${reviewer}', 'Published a downloaded web logo candidate for MVP presentation.', CURRENT_TIMESTAMP(6)`);
  statements.push('FROM asset_presentation ap');
  statements.push(`WHERE ap.chain_id = 4663 AND ap.source_name = '${sourceName}'`);
  statements.push('  AND NOT EXISTS (');
  statements.push('      SELECT 1 FROM asset_presentation_review_event event');
  statements.push('      WHERE event.chain_id = ap.chain_id');
  statements.push('        AND event.contract_address = ap.contract_address');
  statements.push(`        AND event.reviewer = '${reviewer}'`);
  statements.push('  );');
  statements.push('');

  fs.writeFileSync(migrationPath, `${statements.join('\n')}\n`);
  console.log(`Published ${selected.length} web logo candidates.`);
  console.log(`Migration: ${path.relative(root, migrationPath)}`);
  console.log(`Assets: ${path.relative(root, outputDirectory)}`);
}

main();
