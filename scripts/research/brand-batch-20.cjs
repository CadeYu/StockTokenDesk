const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '../..');
const baseUrl = process.env.BASE_URL || 'http://127.0.0.1:8080';
const migrationPath = path.join(root, 'backend/src/main/resources/db/migration/V20__curated_brand_presentation_seed_5.sql');
const relationshipMigrationPath = path.join(root, 'backend/src/main/resources/db/migration/V21__complete_jpm_brand_relationship_evidence.sql');
const logoPath = path.join(root, 'frontend/public/assets/brands/chase.svg');
const migration = fs.readFileSync(migrationPath, 'utf8');
const relationshipMigration = fs.readFileSync(relationshipMigrationPath, 'utf8');

const checks = [
  ['migration exists', migration.includes("WHERE e.ticker = 'JPM'")],
  ['relationship migration exists', relationshipMigration.includes("ticker = 'JPM'")],
  ['migration is idempotent', migration.includes('NOT EXISTS (SELECT 1 FROM asset_presentation existing')],
  ['token identity is not replaced by brand name', migration.includes('COALESCE(p.display_name, p.legal_name, e.ticker)')],
  ['official relationship source is recorded', relationshipMigration.includes('https://www.jpmorganchase.com/about')],
  ['local logo exists', fs.existsSync(logoPath)],
  ['local logo is SVG', fs.existsSync(logoPath) && fs.readFileSync(logoPath, 'utf8').includes('<svg')]
];

async function verifyHomepage() {
  const catalogResponse = await fetch(`${baseUrl}/api/catalog`);
  if (!catalogResponse.ok) throw new Error(`catalog HTTP ${catalogResponse.status}`);
  const catalog = await catalogResponse.json();
  const token = catalog.candidates.find((candidate) => candidate.ticker === 'JPM');
  if (!token) throw new Error('JPM is missing from the catalog');
  const homepageResponse = await fetch(`${baseUrl}/api/catalog/${token.chainId}/${token.contractAddress}/homepage`);
  if (!homepageResponse.ok) throw new Error(`JPM homepage HTTP ${homepageResponse.status}`);
  const homepage = await homepageResponse.json();
  const presentation = homepage.presentation;
  return {
    tokenIdentityMatchesDirectory: homepage.token?.contractAddress?.toLowerCase() === token.contractAddress.toLowerCase(),
    companyNamePreserved: homepage.presentation?.companyName === 'JPMORGAN CHASE & CO',
    logoPublished: presentation?.logoSrc === '/assets/brands/chase.svg',
    reviewApproved: presentation?.reviewStatus === 'APPROVED',
    sourceRecorded: presentation?.sourceName === 'JPMC_OFFICIAL_BRAND+SIMPLE_ICONS_CC0',
    officialRelationshipSource: presentation?.sourceUrl === 'https://www.jpmorganchase.com/about'
  };
}

(async () => {
  let homepageChecks = null;
  try {
    homepageChecks = await verifyHomepage();
    for (const [name, passed] of Object.entries(homepageChecks)) checks.push([`homepage: ${name}`, passed]);
  } catch (error) {
    checks.push(['homepage reachable', false]);
    console.error(error.message);
  }
  const failed = checks.filter(([, passed]) => !passed);
  console.log(JSON.stringify({
    batch: 'F16.7A-20',
    assets: ['JPM'],
    baseUrl,
    checks: Object.fromEntries(checks),
    passed: failed.length === 0,
    failed: failed.map(([name]) => name)
  }, null, 2));
  if (failed.length > 0) process.exitCode = 1;
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
