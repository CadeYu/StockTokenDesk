import { expect, test, type Page } from '@playwright/test';
import { fallbackAssetVisual } from '../src/features/catalog/asset-theme';

const address = '0x0000000000000000000000000000000000000001';
const token = { chainId: 4663, contractAddress: address, rhjUid: 'rhj-uid', ticker: 'RBLX', tokenName: 'Roblox Stock Token', mappingStatus: 'REVIEW_REQUIRED' } as const;
const review = { status: 'REVIEW_REQUIRED', reason: 'Review required', source: 'StockTokenDesk', sourceUrl: null, observedAt: null } as const;
const homepage = {
  issuerIdentityConflict: false, editorialSceneSrc: null, token, presentation: fallbackAssetVisual(token),
  companyProfile: { chainId: 4663, contractAddress: address, ticker: 'RBLX', qualityStatus: 'UNAVAILABLE', displayName: null, legalName: null, exchange: null, sector: null, industry: null, website: null, source: null, sourceUrl: null, observedAt: null },
  fundIdentity: null, financialMetrics: [],
  financialPresentation: { ...review, title: 'Financial metrics unavailable', displayStatus: 'NOT_YET_AVAILABLE' },
  underlyingSecurity: review, presentationStatus: { ...review, status: 'FALLBACK' }, companyProfileStatus: review,
  financialMetricsStatus: { ...review, status: 'UNAVAILABLE' }, filingStatus: { ...review, status: 'UNAVAILABLE' },
  poolDiscoveryStatus: { ...review, status: 'AVAILABLE' }, tradingCapabilityStatus: review,
  dataQuality: { status: 'FALLBACK', reason: 'Test fixture' },
};

async function mockMarket(page: Page) {
  await page.route('**/api/catalog/4663/' + address, route => route.fulfill({ json: { status: 'FOUND', observedDate: '2026-12-30', candidates: [token] } }));
  await page.route('**/api/catalog/4663/' + address + '/homepage', route => route.fulfill({ json: homepage }));
  await page.route('**/api/chains/4663/tokens/' + address + '/quote-routes', route => route.fulfill({ json: {
    chainId: 4663, stock: { address, symbol: 'RBLX', decimals: 18 }, settlement: { address: '0x0000000000000000000000000000000000000002', symbol: 'USDG', decimals: 6 },
    routes: [{ protocol: 'v3', poolId: '0x0000000000000000000000000000000000000003', feePips: 3000, quoter: '0x0000000000000000000000000000000000000004', quoteSupported: true }], localFork: false, mainnetExecution: false,
  } }));
  await page.route('**/api/chains/4663/tokens/' + address + '/pool-activity**', route => route.fulfill({ status: 503 }));
}

test('desktop visual audit captures protocol workbenches', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Markets' })).toBeVisible();
  await page.screenshot({ path: '/tmp/stocktokendesk-markets-desktop.png', fullPage: true });
  await page.goto('/pools');
  await expect(page.getByRole('heading', { name: 'Pool explorer' })).toBeVisible();
  await page.screenshot({ path: '/tmp/stocktokendesk-pools-desktop.png', fullPage: true });
  await mockMarket(page);
  await page.goto('/market/4663/' + address);
  await expect(page.getByRole('heading', { name: /RBLX \/ RHJ/ })).toBeVisible();
  const activeTrade = page.locator('.market-workspace-nav a[href=\"#trade\"]');
  await expect(activeTrade).toHaveText('Trade');
  await expect(activeTrade).toHaveCSS('color', 'rgb(9, 32, 25)');
  await page.screenshot({ path: '/tmp/stocktokendesk-market-desktop.png', fullPage: true });
  await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 1440);
});
