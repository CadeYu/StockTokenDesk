import { expect, test } from '@playwright/test';
import { fallbackAssetVisual } from '../src/features/catalog/asset-theme';

const address = '0x95052ddcd5dc25641657424a8cf04834997e1730';
const token = {chainId: 4663, contractAddress: address, ticker: 'SATS', rhjUid: 'rhj-uid',
  tokenName: 'EchoStar Stock Token', mappingStatus: 'REVIEW_REQUIRED'} as const;

test('SATS issuer conflict keeps filings unrequested and the scene unmounted', async ({page}) => {
  const review = {status: 'REVIEW_REQUIRED', reason: 'Issuer identity under review', source: 'RHJ', sourceUrl: null, observedAt: null};
  const homepage = {
    token, issuerIdentityConflict: true, editorialSceneSrc: '/assets/scenes/sats.svg', presentation: fallbackAssetVisual(token),
    companyProfile: {chainId: 4663, contractAddress: address, ticker: 'SATS', qualityStatus: 'UNAVAILABLE',
      displayName: null, legalName: null, exchange: null, sector: null, industry: null, website: null, source: null, sourceUrl: null, observedAt: null},
    financialMetrics: [], financialPresentation: {...review, title: 'Financial metrics withheld', displayStatus: 'ISSUER_REVIEW_REQUIRED'},
    fundIdentity: null, underlyingSecurity: review, presentationStatus: review, companyProfileStatus: review,
    financialMetricsStatus: review, filingStatus: review, poolDiscoveryStatus: review, tradingCapabilityStatus: review, dataQuality: review
  };
  let filingRequests = 0;
  let releaseHomepage!: () => void;
  const pending = new Promise<void>(resolve => { releaseHomepage = resolve; });
  await page.route('**/api/**', async route => {
    const path = new URL(route.request().url()).pathname;
    if (path === `/api/catalog/4663/${address}`) return route.fulfill({json: {status: 'FOUND', observedDate: '2026-12-23', candidates: [token]}});
    if (path.endsWith('/homepage')) {
      await pending;
      return route.fulfill({json: homepage});
    }
    if (path.endsWith('/events')) filingRequests++;
    return route.fulfill({status: 503});
  });
  await page.goto(`/market/4663/${address}`);
  await expect(page.getByText('Loading asset homepage…')).toBeVisible();
  releaseHomepage();
  await expect(page.getByRole('region', {name: 'Asset data status'})).toContainText('REVIEW REQUIRED');
  await expect(page.locator('.asset-editorial-scene, .filing-card, .financial-metrics-period')).toHaveCount(0);
  await expect(page.getByText(/Strive/i)).toHaveCount(0);
  expect(filingRequests).toBe(0);
});
