import { expect, test, type Page } from '@playwright/test';

const id = (n: number, width = 40) => `0x${n.toString(16).padStart(width, '0')}`;
const stock = {address: id(1), symbol: 'STK', decimals: 0};
const settlement = {address: id(2), symbol: 'USDG', decimals: 6};
const pools = Array.from({length: 14}, (_, i) => ({
  protocol: i % 2 ? 'v4' : 'v3', poolId: id(i + 20, i % 2 ? 64 : 40),
  quoter: id(3), feePips: i === 3 ? 8388608 : 500,
  quoteSupported: i !== 3
}));
const market = `/market/4663/${stock.address}`;
const base = `/api/chains/4663/tokens/${stock.address}`;
const leader = pools[0], best = pools[1], quiet = pools.at(-1)!;
const tape = (page: Page, panel = 'trade') => page.locator(`#${panel}-panel`).getByRole('region', {name: 'Pool activity tape'});

type ActivityFault = 'unavailable' | 'foreign pool' | 'wrong duration' | 'missing bucket' | 'short series';

async function openMarket(page: Page, reviewed = leader, fault?: ActivityFault, source = 'TEST_FIXTURE') {
  const quotes: string[] = [], windows: string[] = [], unexpected: string[] = [];
  await page.route('**/api/**', async route => {
    const req = route.request();
    const {pathname, searchParams} = new URL(req.url());
    if (req.method() !== 'GET') {
      unexpected.push(`${req.method()} ${pathname}`);
      return route.abort();
    }
    if (pathname === `/api/catalog/4663/${stock.address}`) return route.fulfill({json: {status: 'FOUND', observedDate: '2026-12-16',
      candidates: [{chainId: 4663, contractAddress: stock.address, ticker: 'STK', tokenName: 'Test stock', rhjUid: 'test', mappingStatus: 'REVIEW_REQUIRED'}]}});
    if (pathname === `/api/catalog/4663/${stock.address}/homepage`) return route.fulfill({status: 503});
    if (pathname === `${base}/quote-routes`) return route.fulfill({json: {chainId: 4663, stock, settlement, routes: pools.map(p => ({...p, executionReviewed: p === reviewed})), localFork: false, mainnetExecution: true}});
    if (pathname.endsWith('/events')) return route.fulfill({json: []});
    if (pathname === `${base}/pool-activity`) {
      const window = searchParams.get('window')!;
      windows.push(window);
      if (fault === 'unavailable' && windows.length === 1) return route.fulfill({status: 503, contentType: 'application/problem+json', body: JSON.stringify({code: 'POOL_ACTIVITY_UNAVAILABLE', detail: 'Pool activity provider unavailable'})});
      const day = window === '24h';
      const activity = {chainId: 4663, token: stock.address, window,
        startTime: day ? '2026-12-15T00:00:00Z' : '2026-12-09T00:00:00Z', endTime: '2026-12-16T00:00:00Z',
        bucketSeconds: day ? 43200 : 302400, coverage: [true, !day], source, lastIndexedAt: '2026-12-15T12:00:00Z', ...(source === 'RPC_INDEXER' ? {freshnessBasis: 'LATEST_SWAP'} : {}), status: 'AVAILABLE',
        pools: pools.slice(0, -1).map((p, i) => ({poolId: p.poolId,
          volumeRaw: [String((20 - i) * 1_000_000), day ? '123456789' : '1000000'], swapCount: [1, 1]}))};
      if (windows.length === 1) {
        if (fault === 'foreign pool') activity.pools[0].poolId = id(9000);
        if (fault === 'wrong duration') activity.startTime = '2026-12-15T01:00:00Z';
        if (fault === 'missing bucket') activity.coverage.pop();
        if (fault === 'short series') activity.pools[0].volumeRaw.pop();
      }
      return route.fulfill({json: activity});
    }
    const p = pools.find(p => pathname === `/api/chains/4663/${p.protocol}/pools/${p.poolId}/quote`);
    if (!p) { unexpected.push(pathname); return route.abort(); }
    quotes.push(p.poolId);
    const output = p === best ? '200' : '100';
    return route.fulfill({json: {chainId: 4663, kind: `${p.protocol.toUpperCase()}_EXACT_INPUT_PREVIEW`,
      executable: false, quoter: p.quoter, direction: 'BUY', tokenIn: settlement, tokenOut: stock,
      amountInRaw: '1000000', slippageBps: 0, expectedOutRaw: output, minimumOutRaw: output,
      blockNumber: 42, blockHash: id(42, 64), observedAt: '2026-12-16T00:00:00Z',
      ...(p.protocol === 'v3' ? {pool: p.poolId, feePips: p.feePips} : {poolId: p.poolId, poolManager: id(4),
        poolKey: {currency0: stock.address, currency1: settlement.address, feePips: p.feePips, tickSpacing: 10, hooks: id(0)}})}});
  });
  await page.goto(market);
  return {quotes, windows, unexpected};
}

for (const panel of ['trade']) {
  test(`${panel} tape distinguishes covered volume, gaps and quiet pools across filters`, async ({page}) => {
    const {quotes, windows, unexpected} = await openMarket(page);
    const region = tape(page, panel);
    const chart = (pool: typeof leader) => region.getByRole('slider', {name: `${pool.protocol.toUpperCase()} ${pool.poolId} activity bucket`});
    await expect(region.getByRole('status')).toContainText('1/2 buckets covered');
    await expect(region.getByRole('status')).toContainText('Snapshot captured at: 2026-12-15T12:00:00Z');
    await expect(region.getByRole('status')).toContainText('2026-12-15T12:00:00');
    await expect(chart(leader)).toHaveAttribute('aria-valuetext', /20 USDG \/ 1 swaps/);
    await chart(leader).press('ArrowRight');
    await expect(chart(leader)).toHaveAttribute('aria-valuetext', /Coverage gap/);
    await expect(chart(best)).toHaveAttribute('aria-valuetext', /Coverage gap/);
    await expect(region.getByText('20 USDG', {exact: true})).toBeVisible();
    await region.getByRole('button', {name: 'V4', exact: true}).click();
    await expect(chart(leader)).toHaveCount(0);
    await expect(chart(best)).toBeVisible();
    await expect(chart(quiet)).toHaveCount(0);
    await region.getByRole('button', {name: /Show quiet/}).click();
    await expect(chart(quiet)).toHaveAttribute('aria-valuetext', /0 USDG \/ 0 swaps/);
    await chart(quiet).press('ArrowRight');
    await expect(chart(quiet)).toHaveAttribute('aria-valuetext', /Coverage gap/);
    await region.getByRole('button', {name: '7d', exact: true}).click();
    await expect(region.getByRole('status')).toContainText('Complete coverage');
    await expect(region.getByText('20 USDG', {exact: true})).toBeVisible();
    await region.getByRole('button', {name: 'V3', exact: true}).click();
    await expect(chart(best)).toHaveCount(0);
    await expect(chart(leader)).toBeVisible();
    await expect(region.getByText('21 USDG', {exact: true})).toBeVisible();
    expect(windows).toEqual(['24h', '7d']);
    expect(quotes).toEqual([]);
    expect(unexpected).toEqual([]);
  });
}

for (const reviewed of [leader, best]) test(`quotes only visible supported pools, enabling only the reviewed ${reviewed.protocol} route`, async ({page}) => {
  const {quotes, unexpected} = await openMarket(page, reviewed);
  const region = tape(page);
  const radio = (p: typeof leader) => region.getByRole('radio', {name: `${p.protocol.toUpperCase()} / ${p.poolId}`, exact: true});
  const review = page.getByRole('button', {name: 'Review quote', exact: true});
  await expect(region.getByRole('slider')).toHaveCount(8);
  const order = () => region.getByRole('radio').evaluateAll(radios => radios.map(r => (r as HTMLInputElement).value));
  const pageOne = pools.slice(0, 8).map(p => p.poolId);
  expect(await order()).toEqual(pageOne);
  await page.getByLabel('Pay (USDG)').fill('1');
  await page.getByLabel('Slippage (bps)').fill('0');
  await page.locator('#trade-refresh').click();
  await expect(page.locator('#trade-status')).toContainText('Compared at the same block');
  expect([...quotes].sort()).toEqual(pools.slice(0, 8).filter(p => p.quoteSupported).map(p => p.poolId).sort());
  await expect(region.getByRole('radio', {checked: true})).toHaveCount(0);
  await expect(review).toBeDisabled();
  expect(await order()).toEqual(pageOne);
  await expect(region.locator('.trade-route').filter({hasText: 'Highest observed volume'})).toContainText(leader.poolId);
  const bestRow = region.locator('.trade-route').filter({hasText: 'Best comparable quote on this page'});
  await expect(bestRow).toContainText(best.poolId);
  await expect(radio(pools[3])).toBeDisabled();
  for (const pool of [best, leader]) {
    await radio(pool).check();
    await review.click();
    await expect(page.locator('#trade-review')).toContainText(pool.poolId);
    await expect(page.getByRole('button', {name: 'Connect and request plan'})).toHaveCount(pool === reviewed ? 1 : 0);
  }
  await region.getByRole('button', {name: 'Next pools'}).click();
  await expect(review).toBeDisabled();
  await expect(page.locator('#trade-review')).toHaveCount(0);
  await expect(region.getByRole('slider')).toHaveCount(5);
  quotes.length = 0;
  await page.locator('#trade-refresh').click();
  await expect(page.locator('#trade-status')).toContainText('5 of 5 pools quoted');
  expect([...quotes].sort()).toEqual(pools.slice(8, -1).map(p => p.poolId).sort());
  expect(unexpected).toEqual([]);
});

test('RPC index activity exposes live source controls', async ({page}) => {
  const {windows, unexpected} = await openMarket(page, leader, undefined, 'RPC_INDEXER');
  const region = tape(page);
  await expect(region.getByRole('status')).toContainText('Source: RPC_INDEXER');
  await expect(region.getByRole('status')).toContainText('Latest observed swap: 2026-12-15T12:00:00Z');
  await expect(region.getByRole('status')).toContainText('index head timestamp is unavailable');
  await expect(region.getByRole('button', {name: 'Refresh activity', exact: true})).toBeVisible();
  await region.getByRole('button', {name: 'Refresh activity', exact: true}).click();
  await expect(region.getByRole('status')).toContainText('Source: RPC_INDEXER');
  expect(windows).toEqual(['24h', '24h']);
  expect(unexpected).toEqual([]);
});

for (const fault of ['unavailable', 'foreign pool', 'wrong duration', 'missing bucket', 'short series'] as const) {
  test(`activity ${fault} leaves volume unknown until a successful retry`, async ({page}) => {
    const {windows, quotes, unexpected} = await openMarket(page, leader, fault);
    const region = tape(page);
    const failureDetail = fault === 'unavailable'
      ? 'POOL_ACTIVITY_UNAVAILABLE: Pool activity provider unavailable'
      : 'Invalid pool activity response.';
    await expect(region.getByRole('status')).toContainText(`Activity unavailable. Coverage and freshness unknown. ${failureDetail}`);
    await expect(region.getByText('Volume unknown', {exact: true})).toBeVisible();
    await expect(region.getByText('0 USDG', {exact: true})).toHaveCount(0);
    await region.getByRole('button', {name: 'Retry activity'}).click();
    await expect(region.getByRole('status')).toContainText('1/2 buckets covered');
    await expect(region.getByText('20 USDG', {exact: true})).toBeVisible();
    expect(windows).toEqual(['24h', '24h']);
    expect(quotes).toEqual([]);
    expect(unexpected).toEqual([]);
  });
}
