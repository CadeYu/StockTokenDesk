// Requires the RBLX fixture at heights 132880144..132880180 and an unindexed TTWO pool.
const { chromium } = require(require.resolve('@playwright/test', {paths: [require('node:path').resolve(__dirname, '../../frontend')]}));
const assert = require('node:assert/strict');
const sample = require('../../backend/src/test/resources/market/rblx-usdg-v3-receipt.json');
const url = process.env.STOCKDESK_URL || 'http://127.0.0.1:3000';
const ttwo = require('../../docs/project/snapshots/2026-12-08-ttwo-usdg-route.json');
const T = 0x6b17a971;
const iso = delta => new Date((T + delta) * 1000).toISOString();
const isAnalysis = response => new URL(response.url()).pathname.endsWith('/range-analysis/time');

async function openMarket(page, symbol) {
  await page.goto(`${url}/?q=${symbol}`);
  await page.getByRole('link', {name: new RegExp(`^${symbol} `)}).first().click();
  await page.waitForURL('**/market/4663/**');
  await page.locator('#lp-pool').waitFor();
}

async function run(page) {
  await openMarket(page, 'RBLX');
  const field = id => page.locator(`#lp-${id}`);
  assert.equal(await field('timezone').inputValue(), 'America/New_York');
  await field('pool').selectOption(sample.pool);
  await field('lower').fill('60');
  await field('upper').fill('70');
  await page.clock.setFixedTime(new Date(iso(0)));
  for (const [label, hours] of [['1h', 1], ['4h', 4], ['1d', 24], ['7d', 168]]) {
    await field('presets').getByRole('button', {name: label, exact: true}).click();
    assert.equal(await field('to-time').inputValue(), '2026-12-08T01:53:37');
    assert.equal(Date.parse(`${await field('from-time').inputValue()}-05:00`), (T - hours * 3600) * 1000);
  }
  for (const [value, message] of [['2026-11-01T01:30', /ambiguous.*UTC/i], ['2026-03-08T02:30', /does not exist.*UTC/i]]) {
    await field('from-time').fill(value);
    await field('submit').click();
    assert.match(await field('from-time').evaluate(input => input.validationMessage), message);
  }

  async function analyze(delta, expectedCoverage, bounds, {newYork = false, minute = false} = {}) {
    await field('timezone').selectOption(newYork ? 'America/New_York' : 'UTC');
    const utc = iso(delta);
    const wall = new Date(Date.parse(utc) - (newYork ? 5 * 3600000 : 0)).toISOString().slice(0, minute ? 16 : 19);
    for (const id of ['from-time', 'to-time']) await field(id).fill(wall);
    const [response] = await Promise.all([page.waitForResponse(isAnalysis), field('submit').click()]);
    const request = new URL(response.url());
    assert.equal(request.pathname, `/api/chains/4663/v3/pools/${await field('pool').inputValue()}/range-analysis/time`);
    assert.deepEqual(Object.fromEntries(request.searchParams), {fromTime: utc, toTime: utc, lower: await field('lower').inputValue(), upper: await field('upper').inputValue()});
    assert.equal(response.status(), 200, await response.text());
    const body = await response.json();
    assert.equal(body.analysis.coverage, expectedCoverage);
    assert.deepEqual([body.resolvedFromBlock, body.resolvedToBlock], bounds);
    for (const name of ['normalizedFromTime', 'normalizedToTime']) assert.equal(Date.parse(body[name]), Date.parse(utc));
    await field('time-summary').filter({hasText: `Normalized UTC: ${body.normalizedFromTime} to ${body.normalizedToTime}`}).waitFor();
    assert.ok((await field('time-summary').innerText()).includes(bounds[0] === null ? 'Resolved blocks unavailable' : `Resolved blocks: ${bounds.join(' to ')}`));
    return body.analysis;
  }
  if (process.argv.includes('--reorg')) {
    await analyze(0, 'REORG_PENDING', [null, null]);
    assert.match(await field('result').innerText(), /Reorg pending.*totals unavailable/s);
    assert.equal(await field('swaps').locator('dl').count(), 0);
    return;
  }
  const blocks = [132880161, 132880170];
  const complete = await analyze(0, 'COMPLETE', blocks, {newYork: true});
  assert.deepEqual([complete.insideCount, complete.outsideCount], [1, 0]);
  assert.equal(complete.swaps[0].transactionHash, sample.receipt.transactionHash);
  assert.equal(complete.swaps[0].stockAmountRaw, sample.amount1);
  assert.equal(complete.swaps[0].settlementAmountRaw, sample.amount0);
  assert.match(await field('result').innerText(), /65\.04/);
  await field('lower').fill('70');
  await field('upper').fill('80');
  await analyze(0, 'COMPLETE', blocks);
  assert.match(await field('result').innerText(), /Inside range: 0\. Outside range: 1/);
  await analyze(-1, 'COMPLETE', [132880151, 132880160]);
  assert.match(await field('result').innerText(), /No swaps in this window/);
  async function unknown(delta, options) {
    const report = await analyze(delta, 'TIME_COVERAGE_UNKNOWN', [null, null], options);
    assert.equal(report.insideCount, null);
    const text = await field('result').innerText();
    assert.match(text, /Time coverage unknown.*totals unavailable/s);
    assert.doesNotMatch(text, /No swaps|Inside range:|0x[0-9a-f]{64}/i);
  }
  await unknown(-2);
  await unknown(1);
  await unknown(-37, {minute: true});
  // Delay delivery of a real response until the next query has rendered.
  await page.evaluate(() => {
    const fetch = window.fetch.bind(window);
    window.fetch = async (input, init) => {
      if (!String(input).includes('/range-analysis/time?')) return fetch(input, init);
      window.fetch = fetch;
      const response = await fetch(input, {...init, signal: undefined});
      await new Promise(resolve => { window.releaseRange = resolve; });
      return response;
    };
  });
  await field('submit').click();
  await page.waitForFunction(() => typeof window.releaseRange === 'function');
  await analyze(0, 'COMPLETE', blocks);
  await page.evaluate(() => window.releaseRange());
  await page.evaluate(() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve))));
  assert.match(await field('result').innerText(), /Inside range: 0\. Outside range: 1/);
  await openMarket(page, 'TTWO');
  await field('pool').selectOption(ttwo.creation.poolAddress);
  await field('lower').fill('60');
  await field('upper').fill('70');
  await unknown(0);
}

(async () => {
  const browser = await chromium.launch({channel: 'chrome', headless: true});
  try { await run(await browser.newPage()); console.log('PASS LP time-window acceptance'); }
  finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
