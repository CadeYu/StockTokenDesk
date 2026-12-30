import { test, expect } from '@playwright/test';

for (const symbol of ['RBLX', 'TTWO']) {
  test(`open ${symbol} from the directory and return`, async ({page}) => {
    await page.goto('/markets');
    await expect(page.getByRole('status')).toContainText('205 candidates');
    await page.keyboard.press('/');
    const input = page.getByRole('searchbox');
    await expect(input).toBeFocused();
    await input.fill(symbol);
    await expect(page.locator('.row')).toHaveCount(1);
    await input.press('Enter');
    await expect(page.getByRole('heading', {name: new RegExp(`${symbol} \/ RHJ`)})).toBeVisible();
    await page.reload();
    await expect(page.getByText('RHJ UID')).toBeVisible();
    await page.getByText('← Stock directory').click();
    await expect(input).toHaveValue(symbol);
  });
}

test('recover after a dependency failure and show empty results', async ({page}) => {
  const dependency = '**/api/catalog?q=TTWO';
  await page.route(dependency, route => route.fulfill({status:503}));
  await page.goto('/markets?q=TTWO');
  await expect(page.locator('main').getByRole('alert')).toContainText('503');
  await page.unroute(dependency);
  await page.getByRole('button', {name:'Retry'}).click();
  await expect(page.locator('.row')).toContainText('TTWO');
  await page.getByRole('searchbox').fill('no-such-rhj-token');
  await expect(page.getByRole('status')).toContainText('No matches');
});

test('uses one neutral workbench theme for different assets', async ({page}) => {
  const backgrounds: string[] = [];
  for (const path of [
    '/market/4663/0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8',
    '/market/4663/0x5e81213613b6b86eab4c6c50d718d34359459786'
  ]) {
    await page.goto(path);
    await expect(page.locator('.asset-overview')).toBeVisible();
    backgrounds.push(await page.locator('.asset-overview').evaluate((element) => getComputedStyle(element).backgroundColor));
  }
  expect(backgrounds[0]).toBe(backgrounds[1]);
});

test('market research stays on the independent frontend', async ({page}) => {
  const path = '/market/4663/0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8';
  await page.goto(path);
  await page.getByRole('link', {name: 'Pool discovery'}).click();
  await expect(page.getByText('Uniswap V3 pools created')).toBeVisible();
  await expect(page).toHaveURL(`${path}#discovery-title`);
  await expect(page.getByRole('link', {name: 'LP analysis'})).toHaveCount(0);
  await expect(page.locator('#lp-analysis')).toHaveCount(0);
  await expect(page.getByRole('heading', {name: 'What this token represents'})).toBeVisible();
  await expect(page.getByRole('heading', {name: /Latest filing|Saved filings/})).toBeVisible();
});

test('unknown contract and mismatched catalog identity cannot open a trading form', async ({page}) => {
  const path = '/market/4663/0x0000000000000000000000000000000000000000';
  await page.goto(path);
  await expect(page.getByText('Token not found in the current catalog.')).toBeVisible();
  const sample = await page.request.get('/api/catalog?q=RBLX');
  await page.route(`**/api/catalog${path.slice('/market'.length)}`, route => route.fulfill({response: sample}));
  await page.reload();
  await expect(page.locator('main').getByRole('alert')).toContainText('different market identity');
  await expect(page.locator('#trade')).toHaveCount(0);
});


test('asset context follows the selected ticker and falls back safely', async ({page}) => {
  const path = '/market/4663/0xaf3d76f1834a1d425780943c99ea8a608f8a93f9';
  const token = {chainId: 4663, contractAddress: '0xaf3d76f1834a1d425780943c99ea8a608f8a93f9', rhjUid: '0x00000000000000000000000000000000c2425be3658540dd8e2424cbf3c5c649', ticker: 'AAPL', tokenName: 'Apple Stock Token', mappingStatus: 'REVIEW_REQUIRED'};
  const presentation = {chainId: 4663, contractAddress: token.contractAddress, ticker: 'AAPL', companyName: 'Apple Inc.', exchange: 'NASDAQ: AAPL', sector: 'Consumer technology', summary: 'A consumer technology business spanning personal devices, software, and services.', motif: 'APPLE_DEVICES', logoSrc: '/assets/apple-logo-white.svg', theme: {id: 'apple-graphite', primaryColor: '#f5f7fa', accentColor: '#a9f0d0', backgroundColor: '#0e1319', panelColor: 'rgba(20, 27, 35, 0.84)', borderColor: 'rgba(169, 240, 208, 0.25)', textColor: '#f5f7fa', mutedColor: '#aeb9c4', contrastMode: 'DARK'}, filingLabel: 'Latest filing summary is not connected', observedAt: '2026-12-21T00:00:00Z', qualityStatus: 'VERIFIED', sourceName: 'PROJECT_CURATED', sourceUrl: null, reviewStatus: 'APPROVED', reviewedAt: '2026-12-21T00:00:00Z', reviewedBy: 'test-reviewer'};
  await page.route(`**/api/catalog${path.slice('/market'.length)}`, route => route.fulfill({json: {status: 'FOUND', observedDate: '2026-12-21', candidates: [token]}}));
  await page.route(`${path.replace('/market', '**/api/catalog')}/homepage`, route => route.fulfill({json: {
    issuerIdentityConflict: false, fundIdentity: null, token, presentation, companyProfile: {chainId: 4663, contractAddress: token.contractAddress, displayName: 'Apple', legalName: 'Apple Inc.', ticker: 'AAPL', exchange: 'NASDAQ', sector: 'Consumer technology', industry: 'Technology hardware, software and services', website: null, source: 'PROJECT_CURATED', sourceUrl: null, observedAt: '2026-12-21T00:00:00Z', qualityStatus: 'CURATED'}, financialMetrics: [], financialPresentation: {displayStatus: 'SOURCE_UNSUPPORTED', title: 'Operating metrics are not mapped from this source', reason: 'No confirmed financial metrics are connected yet. This page will not show estimated or illustrative numbers.', source: 'SEC Company Facts', sourceUrl: null, observedAt: null},
    underlyingSecurity: {status: 'REVIEW_REQUIRED', source: 'RHJ', sourceUrl: null, observedAt: null, reason: 'Review required'}, presentationStatus: {status: 'VERIFIED', source: 'StockTokenDesk', sourceUrl: null, observedAt: presentation.observedAt, reason: 'Verified'}, companyProfileStatus: {status: 'CURATED', source: 'PROJECT_CURATED', sourceUrl: null, observedAt: presentation.observedAt, reason: 'Curated'}, financialMetricsStatus: {status: 'UNAVAILABLE', source: 'SEC Company Facts', sourceUrl: null, observedAt: null, reason: 'No confirmed financial metrics are connected yet. This page will not show estimated or illustrative numbers.'}, filingStatus: {status: 'UNAVAILABLE', source: 'SEC Company Facts', sourceUrl: null, observedAt: null, reason: 'No filing'}, poolDiscoveryStatus: {status: 'AVAILABLE', source: 'StockTokenDesk', sourceUrl: null, observedAt: null, reason: 'Available'}, tradingCapabilityStatus: {status: 'REVIEW_REQUIRED', source: 'StockTokenDesk', sourceUrl: null, observedAt: null, reason: 'Review required'}, dataQuality: {status: 'FALLBACK', reason: 'Some context is missing'}}}));
  await page.goto(path);
  await expect(page.getByRole('heading', {name: /AAPL \/ RHJ/})).toBeVisible();
  await expect(page.getByText('Apple · NASDAQ: AAPL · Robinhood Stock Token')).toBeVisible();
  await expect(page.locator('.asset-overview')).toHaveClass(/motif-apple_devices/);
  await expect(page.locator('.asset-backdrop-art')).toHaveAttribute('src', '/assets/apple-backdrop.svg');
  await expect(page.getByText('Source: PROJECT_CURATED · Quality: CURATED')).toBeVisible();
  await expect(page.getByText('No confirmed financial metrics are connected yet. This page will not show estimated or illustrative numbers.')).toBeVisible();
  await expect(page.getByText('Read-only LP analysis')).toHaveCount(0);
});

test('shows a backend-provided asset presentation and falls back on failure', async ({page}) => {
  const path = '/market/4663/0xaf3d76f1834a1d425780943c99ea8a608f8a93f9';
  await page.route('**/api/catalog/4663/0xaf3d76f1834a1d425780943c99ea8a608f8a93f9', route => route.fulfill({json: {status: 'FOUND', observedDate: '2026-12-21', candidates: [{chainId: 4663, contractAddress: '0xaf3d76f1834a1d425780943c99ea8a608f8a93f9', rhjUid: '0x00000000000000000000000000000000c2425be3658540dd8e2424cbf3c5c649', ticker: 'AAPL', tokenName: 'Apple Stock Token', mappingStatus: 'REVIEW_REQUIRED'}]}}));
  await page.route('**/api/catalog/4663/0xaf3d76f1834a1d425780943c99ea8a608f8a93f9/homepage', route => route.fulfill({status: 503}));
  await page.goto(path);
  await expect(page.getByText('Asset homepage unavailable. Showing verified token identity only.')).toBeVisible();
  await expect(page.getByText('Underlying company context unavailable', {exact: true})).toBeVisible();
});

test('renders SEC reports and classification from the homepage snapshot', async ({page}) => {
  const path = '/market/4663/0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8';
  const url = 'https://www.sec.gov/Archives/edgar/data/1315098/000162828026068253/0001628280-26-068253-index.html';
  await page.route('**/api/catalog/**/homepage', async route => {
    const response = await route.fetch();
    const data = await response.json();
    await route.fulfill({json: {...data, filingStatus: {...data.filingStatus, status: 'VERIFIED'}, secCompany: {
      cik: '0001315098', exchange: 'NYSE', sic: '7372', sector: 'Services', industry: 'Prepackaged Software',
      observedAt: '2026-12-24T02:00:00Z', website: null, sourceUrl: 'https://data.sec.gov/submissions/CIK0001315098.json',
      reports: [{form: '10-Q', filed: '2026-10-29', periodEnd: '2026-09-30', acceptedAt: '2026-10-29T20:17:35Z',
        accession: '0001628280-26-068253', sourceUrl: url}]
    }}});
  });
  await page.goto(path);
  await expect(page.locator('.asset-hero')).toContainText('NYSE: RBLX');
  await expect(page.locator('.filing-card')).toContainText('Period ended 2026-09-30');
  await expect(page.getByText('Accepted Oct 29, 2026, 8:17 PM UTC')).toBeVisible();
  await expect(page.getByRole('link', {name: 'Open SEC filing ↗'})).toHaveAttribute('href', url);
});

test('metrics alone cannot invent a filing', async ({page}) => {
  await page.route('**/api/catalog/**/homepage', async route => {
    const data = await (await route.fetch()).json();
    await route.fulfill({json: {...data, secCompany: null}});
  });
  await page.goto('/market/4663/0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8');
  await expect(page.getByText('No confirmed filing is available for this token.')).toBeVisible();
});

test('renders the reviewed AMAT logo for a server-defined motif', async ({page}) => {
  await page.goto('/market/4663/0x36046893810a7e7fce501229d57dc3fc8c8716d0');
  const logo = page.locator('.motif-applied_materials_semiconductor_equipment img[src="/assets/brands/applied-materials.svg"]');
  await expect(logo).toBeVisible();
  await expect.poll(() => logo.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0);
});
