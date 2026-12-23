(async () => {
  const baseUrl = (process.env.BASE_URL || 'http://127.0.0.1:8080').replace(/\/$/, '');
  const concurrency = 8;
  const homepageStatuses = new Set([
    'VERIFIED',
    'CURATED',
    'FALLBACK',
    'AVAILABLE',
    'UNAVAILABLE',
    'REVIEW_REQUIRED',
    'STALE'
  ]);
  const financialDisplayStatuses = new Set([
    'AVAILABLE',
    'NOT_YET_AVAILABLE',
    'SOURCE_UNSUPPORTED',
    'ISSUER_REVIEW_REQUIRED',
    'FUND_PROFILE_REVIEW_REQUIRED',
    'NOT_APPLICABLE_TO_FUND',
    'DATA_STALE'
  ]);
  const sectionNames = [
    'underlyingSecurity',
    'presentationStatus',
    'companyProfileStatus',
    'financialMetricsStatus',
    'filingStatus',
    'poolDiscoveryStatus',
    'tradingCapabilityStatus'
  ];

  function isAddress(value) {
    return typeof value === 'string' && /^0x[0-9a-f]{40}$/i.test(value);
  }

  function isSectionStatus(value) {
    return value !== null && typeof value === 'object' &&
      homepageStatuses.has(value.status) &&
      (value.source === null || typeof value.source === 'string') &&
      (value.sourceUrl === null || typeof value.sourceUrl === 'string') &&
      (value.observedAt === null || typeof value.observedAt === 'string') &&
      typeof value.reason === 'string' && value.reason.length > 0;
  }

  function isFinancialPresentation(value) {
    return value !== null && typeof value === 'object' &&
      financialDisplayStatuses.has(value.displayStatus) &&
      typeof value.title === 'string' && value.title.length > 0 &&
      typeof value.reason === 'string' && value.reason.length > 0 &&
      typeof value.source === 'string' && value.source.length > 0 &&
      (value.sourceUrl === null || typeof value.sourceUrl === 'string') &&
      (value.observedAt === null || typeof value.observedAt === 'string');
  }

  function validateHomepage(body, token) {
    if (body === null || typeof body !== 'object') return 'response is not an object';
    if (body.token === null || typeof body.token !== 'object') return 'token is missing';
    if (body.token.chainId !== token.chainId ||
        typeof body.token.contractAddress !== 'string' ||
        body.token.contractAddress.toLowerCase() !== token.contractAddress.toLowerCase() ||
        typeof body.token.ticker !== 'string' || typeof body.token.rhjUid !== 'string' ||
        typeof body.token.tokenName !== 'string' || !['VERIFIED', 'REVIEW_REQUIRED', 'UNAVAILABLE'].includes(body.token.mappingStatus)) {
      return 'token identity does not match the directory';
    }
    if (body.presentation === null || typeof body.presentation !== 'object' ||
        body.presentation.chainId !== token.chainId || !isAddress(body.presentation.contractAddress) ||
        body.presentation.contractAddress.toLowerCase() !== token.contractAddress.toLowerCase() ||
        typeof body.presentation.ticker !== 'string' || typeof body.presentation.companyName !== 'string' ||
        typeof body.presentation.theme !== 'object' || body.presentation.theme === null) {
      return 'presentation is incomplete';
    }
    if (body.companyProfile === null || typeof body.companyProfile !== 'object' ||
        body.companyProfile.chainId !== token.chainId ||
        body.companyProfile.contractAddress.toLowerCase() !== token.contractAddress.toLowerCase()) {
      return 'company profile is incomplete';
    }
    if (!isFinancialPresentation(body.financialPresentation)) return 'financialPresentation is invalid';
    if (!Array.isArray(body.financialMetrics)) return 'financialMetrics is not an array';
    if (!body.financialMetrics.every((metric) => metric !== null && typeof metric === 'object' &&
        typeof metric.metric === 'string' && typeof metric.value === 'string' &&
        typeof metric.unit === 'string' && typeof metric.source === 'string' &&
        (metric.sourceType === 'REPORTED' || metric.sourceType === 'DERIVED'))) {
      return 'financialMetrics contains an invalid observation';
    }
    for (const sectionName of sectionNames) {
      if (!isSectionStatus(body[sectionName])) return `${sectionName} is invalid`;
    }
    if (body.dataQuality === null || typeof body.dataQuality !== 'object' ||
        !homepageStatuses.has(body.dataQuality.status) || typeof body.dataQuality.reason !== 'string' ||
        body.dataQuality.reason.length === 0) {
      return 'dataQuality is invalid';
    }
    return null;
  }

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
      let body = null;
      let error = null;
      if (response.ok) {
        body = await response.json();
        error = validateHomepage(body, token);
      } else {
        error = `HTTP ${response.status}`;
      }
      results[index] = {
        ticker: token.ticker,
        address: token.contractAddress,
        status: response.status,
        valid: response.ok && error === null,
        financialDisplayStatus: body?.financialPresentation?.displayStatus || null,
        presentationQuality: body?.presentation?.qualityStatus || null,
        error
      };
    }
  }

  await Promise.all(Array.from({ length: Math.min(concurrency, directory.candidates.length) }, worker));
  const failed = results.filter((result) => !result.valid);
  const presentationCounts = results.reduce((counts, result) => {
    if (result.financialDisplayStatus) {
      counts[result.financialDisplayStatus] = (counts[result.financialDisplayStatus] || 0) + 1;
    }
    return counts;
  }, {});
  const presentationQualityCounts = results.reduce((counts, result) => {
    if (result.presentationQuality) {
      counts[result.presentationQuality] = (counts[result.presentationQuality] || 0) + 1;
    }
    return counts;
  }, {});
  const statusCounts = results.reduce((counts, result) => {
    if (result.valid) counts[result.status] = (counts[result.status] || 0) + 1;
    return counts;
  }, {});
  const summary = {
    total: results.length,
    passed: results.length - failed.length,
    failed,
    httpStatusCounts: statusCounts,
    financialDisplayStatusCounts: presentationCounts,
    presentationQualityCounts: presentationQualityCounts
  };
  console.log(JSON.stringify(summary, null, 2));
  if (failed.length > 0) process.exitCode = 1;
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
