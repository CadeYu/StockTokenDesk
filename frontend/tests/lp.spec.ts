import { expect, test, type Route } from '@playwright/test';
import receipt from '../../backend/src/test/resources/market/rblx-usdg-v3-receipt.json';

const [settlement, stock] = receipt.tokens;
const pool = receipt.pool;
const sourceUrl = 'https://www.sec.gov/Archives/edgar/data/1315098/000162828026068253/0001628280-26-068253-index.html';
const filing = { id: '0001628280-26-068253', title: 'SEC accepted Form 10-Q', occurredAt: '2026-10-29T20:17:35Z', sourceUrl };
const swap = {height: 132880162, logIndex: 2, transactionHash: receipt.receipt.transactionHash, stockAmountRaw: receipt.amount1, settlementAmountRaw: receipt.amount0, executionPrice: '65.04', inRange: true};
function response(route: Route, analysis: object) {
  const query = Object.fromEntries(new URL(route.request().url()).searchParams);
  return route.fulfill({json: {...query, normalizedFromTime: query.fromTime, normalizedToTime: query.toTime, resolvedFromBlock: null, resolvedToBlock: null,
    analysis: {stock, settlement, chainId: 4663, pool, lower: query.lower, upper: query.upper, gaps: [], swaps: [], insideCount: null, outsideCount: null, unclassifiedCount: null, ...analysis}}});
}
test.beforeEach(async ({page}) => {
  await page.route('**/api/catalog/4663/*', route => route.fulfill({json: {status: 'FOUND', observedDate: '2026-12-07', candidates: [{chainId: 4663, contractAddress: stock.address, rhjUid: 'test', ticker: stock.symbol, tokenName: 'Roblox', mappingStatus: 'REVIEW_REQUIRED'}]}}));
  await page.route('**/quote-routes', route => route.fulfill({json: {chainId: 4663, stock, settlement, routes: [{protocol: 'v3', poolId: pool, quoter: settlement.address, feePips: 10000}]}}));
  await page.route('**/events', route => route.fulfill({json: [filing]}));
  await page.goto(`/market/4663/${stock.address}`);
  await page.getByLabel('Lower price').fill('60');
  await page.getByLabel('Upper price').fill('70');
});

test('distinguishes missing evidence from zero and invalidates evidence on edit', async ({page}) => {
  await page.getByRole('button', {name: '1h', exact: true}).click();
  const result = page.getByRole('region', {name: 'Range analysis results'});
  const submit = page.getByRole('button', {name: 'Analyze range'});
  for (const coverage of ['PARTIAL', 'REORG_PENDING', 'TIME_COVERAGE_UNKNOWN']) {
    await page.route('**/range-analysis/time?*', route => response(route, {coverage, swaps: [swap], gaps: [{from: 40, to: 41}]}), {times: 1});
    await submit.click();
    await expect(result).toContainText('Window totals unavailable.');
    await expect(result).toContainText('Coverage gap: blocks 40 to 41.');
    await expect(result).not.toContainText('No swaps');
    await expect(result.getByText(swap.transactionHash)).toHaveCount(coverage === 'PARTIAL' ? 1 : 0);
  }
  await page.route('**/range-analysis/time?*', route => response(route, {coverage: 'COMPLETE', insideCount: 0, outsideCount: 0, unclassifiedCount: 0}));
  await submit.click();
  await expect(result).toContainText('No swaps in this window.');
  await page.getByLabel('Upper price').fill('60.000000000000000001');
  await expect(result).toHaveText('');
  await submit.click();
  await expect(result).toContainText('Complete coverage.');
});

test('rejects DST folds and gaps before requesting range evidence', async ({page}) => {
  await page.getByRole('button', {name: '1h', exact: true}).click();
  const start = page.getByLabel('Start date and time');
  for (const [wall, message] of [['2026-11-01T01:30', 'Ambiguous local time'], ['2026-03-08T02:30', 'does not exist']]) {
    await start.fill(wall);
    await page.getByRole('button', {name: 'Analyze range'}).click();
    expect(await start.evaluate((input: HTMLInputElement) => input.validationMessage)).toContain(message);
  }
});

test('compares filing windows independently and preserves exact gross amounts', async ({page}) => {
  await page.getByLabel('SEC EDGAR filing').selectOption(filing.id);
  await expect(page.getByRole('link', {name: 'SEC EDGAR filing'})).toHaveAttribute('href', sourceUrl);
  await expect(page.getByLabel('Time zone')).toHaveValue('UTC');
  await expect(page.getByLabel('Start date and time')).toHaveValue('2026-10-29T20:12:35');
  await expect(page.getByLabel('End date and time')).toHaveValue('2026-10-29T20:17:34');
  await page.route('**/range-analysis/time?*', route => {
    const query = new URL(route.request().url()).searchParams;
    if (query.get('fromTime') === '2026-10-29T20:17:35.000Z' && query.get('toTime') === '2026-10-29T20:22:34.000Z') return route.fulfill({status: 503, json: {code: 'INDEX_UNAVAILABLE', requestId: 'trace-12'}});
    return response(route, {coverage: 'COMPLETE', swaps: [{...swap, stockAmountRaw: '2228743400437546880', settlementAmountRaw: '-111272399'}], insideCount: 1, outsideCount: 0, unclassifiedCount: 0});
  });
  await page.getByRole('button', {name: 'Analyze range'}).click();
  await expect(page.locator('#lp-event-sample')).toHaveText('Event window sample size: 1 swaps.');
  await page.getByRole('button', {name: 'Compare before and after'}).click();
  const before = page.getByRole('row', {name: /Before acceptance/});
  await expect(before.getByRole('cell', {name: '2.22874340043754688 RBLX'})).toBeVisible();
  await expect(before.getByRole('cell', {name: '111.272399 USDG'})).toBeVisible();
  await expect(page.getByRole('row', {name: /After \(including acceptance\)/})).toContainText('Request ID: trace-12');
  await page.getByLabel('Observation window').selectOption('after');
  await expect(page.getByRole('table', {name: /Event window comparison/})).toHaveCount(0);
  await expect(page.getByLabel('Start date and time')).toHaveValue('2026-10-29T20:17:35');
  await page.getByRole('button', {name: '4h', exact: true}).click();
  await expect(page.getByLabel('SEC EDGAR filing')).toHaveValue('');
});
