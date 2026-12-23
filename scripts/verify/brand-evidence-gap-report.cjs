const fs = require('fs');

const baseUrl = process.env.BASE_URL || 'http://127.0.0.1:8080';
const outputPath = process.env.OUTPUT || null;
const concurrency = Number.parseInt(process.env.CONCURRENCY || '8', 10);

if (!Number.isInteger(concurrency) || concurrency < 1 || concurrency > 32) {
  throw new Error('CONCURRENCY must be an integer between 1 and 32');
}

function isObject(value) {
  return value !== null && typeof value === 'object';
}

function classifyGap(homepage) {
  const presentation = homepage?.presentation;
  const profile = homepage?.companyProfile;
  const missing = [];

  if (!isObject(presentation)) missing.push('presentation');
  if (!isObject(profile)) missing.push('companyProfile');
  if (presentation && presentation.qualityStatus !== 'VERIFIED') missing.push('verifiedPresentation');
  if (presentation && presentation.reviewStatus !== 'APPROVED') missing.push('approvedReview');
  if (presentation && (!presentation.logoSrc || typeof presentation.logoSrc !== 'string')) missing.push('logoResource');
  if (presentation && (!presentation.sourceUrl || typeof presentation.sourceUrl !== 'string')) missing.push('sourceEvidence');
  if (profile && profile.qualityStatus !== 'VERIFIED') missing.push('verifiedCompanyProfile');

  return missing;
}

(async () => {
  const directoryResponse = await fetch(`${baseUrl}/api/catalog`);
  if (!directoryResponse.ok) {
    throw new Error(`Catalog directory failed with HTTP ${directoryResponse.status}`);
  }
  const directory = await directoryResponse.json();
  if (!Array.isArray(directory.candidates) || directory.candidates.length === 0) {
    throw new Error('Catalog directory has no candidates');
  }

  const results = [];
  let nextIndex = 0;
  async function worker() {
    while (nextIndex < directory.candidates.length) {
      const index = nextIndex;
      nextIndex += 1;
      const token = directory.candidates[index];
      const endpoint = `${baseUrl}/api/catalog/${token.chainId}/${token.contractAddress}/homepage`;
      const response = await fetch(endpoint);
      const homepage = response.ok ? await response.json() : null;
      const missing = response.ok ? classifyGap(homepage) : [`http:${response.status}`];
      const isIdentityOnly = homepage?.companyProfile?.qualityStatus === 'VERIFIED' &&
        !(homepage?.presentation?.qualityStatus === 'VERIFIED' &&
          homepage?.presentation?.reviewStatus === 'APPROVED' &&
          typeof homepage?.presentation?.logoSrc === 'string' &&
          homepage.presentation.logoSrc.length > 0 &&
          typeof homepage?.presentation?.sourceUrl === 'string' &&
          homepage.presentation.sourceUrl.length > 0);

      if (isIdentityOnly) {
        results[index] = {
          ticker: token.ticker,
          chainId: token.chainId,
          contractAddress: token.contractAddress,
          companyName: homepage?.companyProfile?.displayName || homepage?.presentation?.companyName || null,
          profileQuality: homepage?.companyProfile?.qualityStatus || null,
          presentationQuality: homepage?.presentation?.qualityStatus || null,
          presentationReviewStatus: homepage?.presentation?.reviewStatus || null,
          sourceName: homepage?.presentation?.sourceName || null,
          sourceUrl: homepage?.presentation?.sourceUrl || null,
          logoSrc: homepage?.presentation?.logoSrc || null,
          missing
        };
      }
    }
  }

  await Promise.all(Array.from({ length: Math.min(concurrency, directory.candidates.length) }, worker));
  const gaps = results.filter(Boolean);
  const missingCounts = gaps.reduce((counts, item) => {
    for (const reason of item.missing) counts[reason] = (counts[reason] || 0) + 1;
    return counts;
  }, {});
  const report = {
    generatedAt: new Date().toISOString(),
    baseUrl,
    totalAssets: directory.candidates.length,
    identityOnlyAssets: gaps.length,
    missingCounts,
    assets: gaps
  };
  const serialized = JSON.stringify(report, null, 2);
  if (outputPath) fs.writeFileSync(outputPath, `${serialized}\n`);
  console.log(serialized);
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
