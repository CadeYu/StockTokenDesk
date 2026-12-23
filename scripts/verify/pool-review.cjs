// Requires a running F08 service with the RHJ snapshot imported, and Playwright with Chrome.
const { chromium } = require('node:module').createRequire(require.resolve('../../frontend/package.json'))('@playwright/test');
const archivedQuoteBook = require('./archived-quote-book.cjs');
const assert = require('node:assert/strict');
const samples = require('../../docs/project/snapshots/2026-12-08-rblx-usdg-v3-quote-previews.json');
const v4 = require('../../docs/project/snapshots/2026-12-08-rblx-usdg-v4-quote-previews.json');

async function verify(page, live) {
  const url = process.env.STOCKDESK_URL || 'http://127.0.0.1:3000';
  let failing = false;
  let differentBlocks = false;
  let delayed;
  let delayNext = false;
  await archivedQuoteBook(page, [samples[1].pool, v4[1].response.poolId]);
  if (!live) await page.route('**/pools/*/quote?**', async route => {
    const target = new URL(route.request().url());
    const isV4 = target.pathname.includes('/v4/');
    if (failing && isV4) return route.fulfill({status: 503, json: {detail: 'Source unavailable'}});
    const body = {...(isV4 ? v4[1].response : samples[1])};
    if (!differentBlocks) Object.assign(body, {blockNumber: samples[1].blockNumber, blockHash: samples[1].blockHash});
    body.amountInRaw = target.searchParams.get('amountInRaw');
    if (delayNext && isV4) {
      delayNext = false;
      await new Promise(resolve => { delayed = resolve; });
    }
    await route.fulfill({json: body}).catch(() => {});
  });
  await page.goto(`${url}/market/${samples[1].chainId}/${samples[1].tokenIn.address}`);
  await page.locator('#trade-direction').selectOption('SELL');
  await page.locator('#trade-amount').fill('1');
  await page.locator('#trade-slippage').fill('50');
  const refresh = () => page.locator('#trade-refresh').click();
  const finished = () => page.waitForFunction(() => document.querySelector('#trade-status').textContent.includes('pools quoted'));
  await refresh(); await finished();
  const v4Choice = page.locator('[id^="trade-pool-v4"]');
  const reviewButton = page.locator('#trade-review-button');
  assert(await reviewButton.isDisabled());
  await v4Choice.check(); await reviewButton.click();
  assert.match(await page.locator('#trade-review').innerText(), /Minimum receive/);
  assert((await page.locator('#trade-review').innerText()).includes(v4[1].response.poolId));
  if (!live) {
    assert.match(await page.locator('#trade-status').innerText(), /Compared at the same block/);
    differentBlocks = true;
    await refresh(); await finished();
    assert(await v4Choice.isChecked());
    assert(await page.locator('#trade-review').isHidden());
    assert.match(await page.locator('#trade-status').innerText(), /Different blocks/);
    failing = true;
    await refresh(); await finished();
    assert(await reviewButton.isDisabled());
    assert(!(await page.locator('[id^="trade-pool-v3"]').isChecked()));
    failing = false; delayNext = true;
    await refresh();
    for (let i = 0; !delayed && i < 200; i++) await new Promise(resolve => setTimeout(resolve, 25));
    assert(delayed, 'Expected a pending v4 request');
    await page.locator('#trade-amount').fill('2');
    delayed();
    await page.waitForLoadState('networkidle');
    assert(await reviewButton.isDisabled());
    assert(await page.locator('#trade-review').isHidden());
  }
  assert(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
}
(async () => {
  const browser = await chromium.launch({channel: 'chrome'});
  try {
    const page = await browser.newPage({viewport: {width: 390, height: 844}});
    const errors = []; page.on('pageerror', e => errors.push(e.message));
    await verify(page, process.argv.includes('--live'));
    assert.deepEqual(errors, []);
    console.log('Pool review browser checks passed.');
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
