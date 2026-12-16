import { expect, test, type Page, type Route } from '@playwright/test';
import { parseBook, parseQuote, quoteTerms } from '../src/features/trade/quotes';

const address = (n: number) => `0x${n.toString(16).padStart(40, '0')}`;
const hash = (n: number) => `0x${n.toString(16).padStart(64, '0')}`;
const stock = { address: address(1), symbol: 'STK', decimals: 0 };
const settlement = { address: address(2), symbol: 'USD', decimals: 2 };
const v3 = { protocol: 'v3', poolId: address(3), quoter: address(5), feePips: 3000 } as const;
const v4 = { protocol: 'v4', poolId: hash(4), quoter: address(6), feePips: 500 } as const;
const book = { chainId: 4663, localFork: false, mainnetExecution: false, stock, settlement, routes: [v3, v4] };
const path = `/market/4663/${stock.address}`;
const large = '9007199254740993';
function preview(route: typeof v3 | typeof v4, raw: string, output: string, block = 42) {
  return { kind: `${route.protocol.toUpperCase()}_EXACT_INPUT_PREVIEW`, chainId: 4663, quoter: route.quoter, executable: false,
    tokenIn: settlement, tokenOut: stock, direction: 'BUY', amountInRaw: raw, slippageBps: 0, expectedOutRaw: output, minimumOutRaw: output,
    blockNumber: block, blockHash: hash(block), observedAt: '2026-12-16T00:00:00Z',
    ...(route === v3 ? { pool: v3.poolId, feePips: v3.feePips } : { poolId: v4.poolId, poolManager: address(7),
      poolKey: { currency0: stock.address, currency1: settlement.address, feePips: v4.feePips, tickSpacing: 10, hooks: address(0) } }) };
}
async function market(page: Page, routes = (route: Route) => route.fulfill({ json: book })) {
  await page.route(`**/api/catalog/4663/${stock.address}`, route => route.fulfill({ json: { status: 'FOUND', observedDate: '2026-12-16',
    candidates: [{ chainId: 4663, contractAddress: stock.address, ticker: stock.symbol, tokenName: 'Test stock', rhjUid: 'test', mappingStatus: 'REVIEW_REQUIRED' }] } }));
  await page.route('**/quote-routes', routes);
  await page.route('**/events', route => route.fulfill({ json: [] }));
  await page.goto(path);
}

test('validates route identity, exact input and the minimum output', () => {
  expect(parseBook(book, '4663', stock.address)).toEqual(book);
  expect(() => parseBook({ ...book, routes: [v3, v3] }, '4663', stock.address)).toThrow();
  const terms = quoteTerms(book, 'BUY', '90071992547409.93', '0');
  expect(terms.amountInRaw).toBe(large);
  expect(() => quoteTerms(book, 'SELL', '1.1', '0')).toThrow('decimal places');
  expect(() => quoteTerms(book, 'BUY', '1', '10000')).toThrow('basis points');
  const q = preview(v4, large, '200');
  expect(parseQuote(q, book, v4, terms).amountInRaw).toBe(large);
  for (const change of [{ amountInRaw: '1' }, { minimumOutRaw: '199' }, { poolId: hash(5) }, { poolKey: { ...q.poolKey, currency0: settlement.address } }]) {
    expect(() => parseQuote({ ...q, ...change }, book, v4, terms)).toThrow();
  }
});

test('ranks comparable pools, reviews the selected quote and invalidates it on edit', async ({page}) => {
  let block = 42;
  await page.route('**/quote?*', route => {
    const request = new URL(route.request().url());
    const pool = request.pathname.includes('/v3/') ? v3 : v4;
    return route.fulfill({ json: preview(pool, request.searchParams.get('amountInRaw')!, pool === v3 ? '9007199254740992' : large, pool === v3 ? 42 : block) });
  });
  await market(page);
  await page.getByLabel('Pay (USD)').fill('90071992547409.93');
  await page.getByLabel('Slippage (bps)').fill('0');
  await page.getByRole('button', {name: 'Get quotes'}).click();
  await expect(page.locator('#trade-status')).toContainText('Ranked by expected receive');
  await expect(page.locator('.trade-route').first()).toContainText(v4.poolId);
  await page.getByRole('radio', {name: `V4 / ${v4.poolId}`}).check();
  await page.getByRole('button', {name: 'Review quote'}).click();
  await expect(page.locator('#trade-review')).toBeFocused();
  await expect(page.locator('#trade-review')).toContainText('90071992547409.93 USD');
  await page.getByLabel('Pay (USD)').fill('1');
  await expect(page.locator('#trade-review')).toHaveCount(0);
  await expect(page.getByRole('button', {name: 'Review quote'})).toBeDisabled();
  block++;
  await page.getByRole('button', {name: 'Refresh quotes'}).click();
  await expect(page.locator('#trade-status')).toContainText('Different blocks');
  await expect(page.locator('.trade-route').first()).toContainText(v3.poolId);
});

test('a late batch cannot replace a fresh quote or its pool-specific failure', async ({page}) => {
  let release!: () => void;
  const held = new Promise<void>(resolve => { release = resolve; });
  await page.route('**/quote?*', async route => {
    const url = new URL(route.request().url());
    const raw = url.searchParams.get('amountInRaw')!;
    if (raw === '100') await held;
    if (url.pathname.includes('/v4/')) return route.fulfill({status: 422, json: { code: 'INSUFFICIENT_LIQUIDITY', requestId: 'test-id' }});
    await route.fulfill({json: preview(v3, raw, raw)});
  });
  await market(page);
  await page.getByLabel('Pay (USD)').fill('1');
  await page.getByLabel('Slippage (bps)').fill('0');
  const first = page.waitForRequest(r => r.url().includes('amountInRaw=100&'));
  await page.getByRole('button', {name: 'Get quotes'}).click();
  await first;
  await page.getByLabel('Pay (USD)').fill('2');
  await page.getByRole('button', {name: 'Refresh quotes'}).click();
  await expect(page.locator('#trade-status')).toContainText('1 of 2 pools quoted');
  release();
  await expect(page.locator('.trade-route').first()).toContainText('Expected receive: 200 STK');
  await expect(page.getByRole('radio', {name: `V4 / ${v4.poolId}`})).toBeDisabled();
  await expect(page.locator('#trade-routes')).toContainText('Request ID: test-id');
});

for (const panel of ['trade-panel', 'lp-panel']) {
  test(`retrying from ${panel} restores both panels with one route request`, async ({page}) => {
    let requests = 0;
    await market(page, route => {
      requests++;
      return requests === 1 ? route.fulfill({status: 503, json: {code: 'ROUTES_UNAVAILABLE'}}) : route.fulfill({json: book});
    });
    for (const id of ['trade-panel', 'lp-panel']) {
      await expect(page.locator(`#${id}`).getByRole('alert')).toContainText('ROUTES_UNAVAILABLE');
    }
    expect(requests).toBe(1);
    await page.locator(`#${panel}`).getByRole('button', {name: 'Retry quote routes'}).click();
    await expect(page.locator('#trade-routes').getByRole('radio')).toHaveCount(2);
    const pools = page.getByLabel('V3 pool for analysis').locator('option');
    await expect(pools).toHaveCount(1);
    await expect(pools).toHaveAttribute('value', v3.poolId);
    expect(requests).toBe(2);
  });
}
