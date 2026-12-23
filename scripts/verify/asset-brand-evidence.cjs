const baseUrl = process.env.BASE_URL || 'http://127.0.0.1:8080';
const concurrency = Number.parseInt(process.env.CONCURRENCY || '8', 10);

if (!Number.isInteger(concurrency) || concurrency < 1 || concurrency > 32) {
  throw new Error('CONCURRENCY must be an integer between 1 and 32');
}

function isObject(value) {
  return value !== null && typeof value === 'object';
}

function classifyBrandEvidence(homepage) {
  const presentation = homepage.presentation;
  const profile = homepage.companyProfile;
  const hasPublishedBrand = presentation.qualityStatus === 'VERIFIED' &&
    presentation.reviewStatus === 'APPROVED' &&
    typeof presentation.sourceUrl === 'string' && presentation.sourceUrl.length > 0 &&
    typeof presentation.logoSrc === 'string' && presentation.logoSrc.length > 0;

  if (hasPublishedBrand) return 'PUBLISHED_VERIFIED';
  if (presentation.qualityStatus === 'VERIFIED' && presentation.reviewStatus === 'APPROVED') {
    return 'CURATED_WITHOUT_EXTERNAL_EVIDENCE';
  }
  if (profile.qualityStatus === 'VERIFIED') return 'IDENTITY_ONLY';
  if (profile.qualityStatus === 'CURATED') return 'PROFILE_CURATED';
  return 'UNAVAILABLE';
}

function validateHomepage(homepage, token) {
  if (!isObject(homepage) || !isObject(homepage.presentation) || !isObject(homepage.companyProfile)) {
    return 'homepage sections are incomplete';
  }
  if (homepage.token?.chainId !== token.chainId ||
      homepage.token?.contractAddress?.toLowerCase() !== token.contractAddress.toLowerCase() ||
      homepage.token?.ticker !== token.ticker) {
    return 'token identity does not match directory';
  }
  const presentation = homepage.presentation;
  const profile = homepage.companyProfile;
  if (!['VERIFIED', 'FALLBACK'].includes(presentation.qualityStatus) ||
      !['DRAFT', 'APPROVED', 'REJECTED', 'RETIRED'].includes(presentation.reviewStatus)) {
    return 'presentation quality or review status is invalid';
  }
  if (!['CURATED', 'VERIFIED', 'UNAVAILABLE'].includes(profile.qualityStatus)) {
    return 'company profile quality status is invalid';
  }
  return null;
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
      const response = await fetch(`${baseUrl}/api/catalog/${token.chainId}/${token.contractAddress}/homepage`);
      const body = response.ok ? await response.json() : null;
      const validationError = response.ok ? validateHomepage(body, token) : `HTTP ${response.status}`;
      results[index] = {
        ticker: token.ticker,
        chainId: token.chainId,
        contractAddress: token.contractAddress,
        valid: response.ok && validationError === null,
        error: validationError,
        brandEvidenceStatus: body && validationError === null ? classifyBrandEvidence(body) : null,
        presentationQuality: body?.presentation?.qualityStatus || null,
        presentationReviewStatus: body?.presentation?.reviewStatus || null,
        presentationSource: body?.presentation?.sourceName || null,
        presentationSourceUrl: body?.presentation?.sourceUrl || null,
        logoSource: body?.presentation?.logoSrc || null,
        companyProfileQuality: body?.companyProfile?.qualityStatus || null,
        companyProfileSource: body?.companyProfile?.source || null,
        companyProfileSourceUrl: body?.companyProfile?.sourceUrl || null
      };
    }
  }

  await Promise.all(Array.from({ length: Math.min(concurrency, directory.candidates.length) }, worker));
  const failed = results.filter((result) => !result.valid);
  const evidenceCounts = results.reduce((counts, result) => {
    if (result.brandEvidenceStatus) counts[result.brandEvidenceStatus] = (counts[result.brandEvidenceStatus] || 0) + 1;
    return counts;
  }, {});
  const summary = {
    generatedAt: new Date().toISOString(),
    baseUrl,
    total: results.length,
    passed: results.length - failed.length,
    failed,
    brandEvidenceStatusCounts: evidenceCounts,
    assets: results
  };
  console.log(JSON.stringify(summary, null, 2));
  if (failed.length > 0) process.exitCode = 1;
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
