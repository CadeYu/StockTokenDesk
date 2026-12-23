// Default: F10.1 December database. With --covered: indexed October filing fixture.
const { chromium } = require(require.resolve('@playwright/test', {paths: [require('node:path').resolve(__dirname, '../../frontend')]}));
const assert = require('node:assert/strict');
const url = process.env.STOCKDESK_URL || 'http://127.0.0.1:3000';
const { readFileSync } = require('node:fs');
const { gunzipSync } = require('node:zlib');
const {pool: filingPool} = require('../../backend/src/test/resources/market/rblx-usdg-v3-receipt.json');
const lower = 60n, upper = 70n;

function loadCapture() {
  const path = require.resolve('../../backend/src/test/resources/market/rblx-october-filing.json.gz');
  const fixture = JSON.parse(gunzipSync(readFileSync(path)).toString('utf8'));
  assert.equal(fixture.chainId, 4663);
  const pool = fixture.pool.toLowerCase();
  assert.equal(pool, filingPool);
  const blocks = fixture.headers.map(h => ({height: Number(h.number), time: Number(h.timestamp), hash: h.hash, parent: h.parentHash}))
    .sort((a, b) => a.height - b.height);
  for (let i = 1; i < blocks.length; i++) {
    assert.equal(blocks[i].height, blocks[i - 1].height + 1, 'Missing captured block');
    assert.equal(blocks[i].parent, blocks[i - 1].hash, 'Disconnected captured block');
    assert.ok(blocks[i].time >= blocks[i - 1].time, 'Block timestamps out of order');
  }
  const byHash = new Map(blocks.map(block => [block.hash, block]));
  const swaps = fixture.swaps.map(log => {
    const block = byHash.get(log.blockHash);
    assert.equal(block?.height, Number(log.blockNumber), 'Swap outside captured chain');
    assert.equal(log.address.toLowerCase(), pool);
    assert.equal(log.topics[0], '0xc42079f94a6350d7e6235f29174924f928cc2ac818eb64fed8004e115fbcca67');
    assert.notEqual(log.removed, true);
    assert.match(log.data, /^0x[0-9a-f]{320}$/i);
    const signedWord = offset => BigInt.asIntN(256, BigInt('0x' + log.data.slice(offset, offset + 64)));
    const usdg = signedWord(2), stock = signedWord(66);
    let bucket = 'unclassifiedCount';
    if (usdg * stock < 0n) {
      // Token0 is USDG (6 decimals), token1 is RBLX (18 decimals).
      const quote = (usdg < 0n ? -usdg : usdg) * 10n ** 12n;
      const shares = stock < 0n ? -stock : stock;
      bucket = lower * shares <= quote && quote <= upper * shares ? 'insideCount' : 'outsideCount';
    }
    return {time: block.time, bucket};
  });
  return {chainId: fixture.chainId, pool, blocks, swaps};
}

async function verifyCovered(page, result, capture, from, to) {
  const start = Date.parse(from) / 1000, end = Date.parse(to) / 1000;
  assert.ok(capture.blocks[0]?.time < start && capture.blocks.at(-1)?.time > end, 'Capture must bracket the window');
  const inWindow = ({time}) => start <= time && time <= end;
  const blocks = capture.blocks.filter(inWindow);
  const swaps = capture.swaps.filter(inWindow);
  const counts = {insideCount: 0, outsideCount: 0, unclassifiedCount: 0};
  for (const swap of swaps) counts[swap.bucket]++;
  const {analysis} = result;
  assert.equal(analysis.chainId, capture.chainId);
  assert.equal(analysis.pool, capture.pool);
  assert.equal(analysis.coverage, 'COMPLETE');
  assert.deepEqual(analysis.gaps, []);
  assert.equal(result.resolvedFromBlock, blocks[0]?.height ?? null);
  assert.equal(result.resolvedToBlock, blocks.at(-1)?.height ?? null);
  for (const [key, expected] of Object.entries(counts)) assert.equal(analysis[key], expected, `${from} ${key}`);
  assert.equal(analysis.swaps.length, swaps.length);
  const summary = `Complete coverage. Inside range: ${counts.insideCount}. Outside range: ${counts.outsideCount}. Unclassified: ${counts.unclassifiedCount}.`;
  await page.locator('#lp-result [role="status"]').filter({hasText: summary}).waitFor();
  await page.locator('#lp-event-sample').filter({hasText: `Event window sample size: ${swaps.length} swaps.`}).waitFor();
}
async function openMarket(page, symbol) {
  await page.goto(`${url}/?q=${symbol}`);
  await page.getByRole('link', {name: new RegExp(`^${symbol} `)}).first().click();
  await page.waitForURL('**/market/4663/**');
}
(async () => {
  const capture = process.argv.includes('--covered') ? loadCapture() : null;
  const browser = await chromium.launch({channel: 'chrome'});
  try {
    const page = await browser.newPage();
    await openMarket(page, 'RBLX');
    await page.locator('#lp-event').selectOption('0001628280-26-068253');
    assert.equal(await page.locator('#lp-event-time').getAttribute('datetime'), '2026-10-29T20:17:35Z');
    assert.match(await page.locator('#lp-event-source').getAttribute('href'), /\/1315098\/000162828026068253\/0001628280-26-068253-index.html$/);
    await page.locator('#lp-pool').selectOption(filingPool);
    await page.locator('#lp-lower').fill(String(lower));
    await page.locator('#lp-upper').fill(String(upper));
    for (const [side, start, end] of [['before', '20:12:35', '20:17:34'], ['after', '20:17:35', '20:22:34']]) {
      await page.locator('#lp-event-window').selectOption(side);
      const [response] = await Promise.all([page.waitForResponse(r => r.url().includes('/range-analysis/time?')), page.locator('#lp-submit').click()]);
      const result = await response.json();
      assert.equal(result.normalizedFromTime, `2026-10-29T${start}Z`);
      assert.equal(result.normalizedToTime, `2026-10-29T${end}Z`);
      if (capture) {
        await verifyCovered(page, result, capture, result.normalizedFromTime, result.normalizedToTime);
        if (side === 'before') {
          assert.doesNotMatch(await page.locator('#lp-swaps').textContent(), /Raw pool amounts|2228743400437546880|-111272399/);
          const card = page.locator('#lp-swaps dl').first();
          assert.equal(await card.locator('dt').filter({hasText: 'Pool received'}).locator('+ dd').innerText(), '2.22874340043754688 RBLX');
          assert.equal(await card.locator('dt').filter({hasText: 'Pool paid'}).locator('+ dd').innerText(), '111.272399 USDG');
        }
        continue;
      }
      assert.equal(result.analysis.coverage, 'TIME_COVERAGE_UNKNOWN');
      await page.locator('#lp-result').getByText(/Time coverage unknown/).waitFor();
      assert.equal(await page.locator('#lp-event-sample').isHidden(), true);
    }
    async function compare() {
      const received = ['20:12:35', '20:17:35'].map(start => page.waitForResponse(response => {
        const target = new URL(response.url());
        return target.pathname.endsWith('/range-analysis/time') && target.searchParams.get('fromTime')?.includes(start);
      }));
      await Promise.all([...received, page.locator('#lp-compare').click()]);
    }
    await compare();
    const rows = page.locator('#lp-comparison tbody tr');
    for (const [index, total] of [1, 27].entries()) {
      const row = rows.nth(index);
      await row.filter({hasText: capture ? /complete/i : /unknown/i}).waitFor();
      const counts = (await row.locator('td').allTextContents()).filter(text => /^\d+$/.test(text));
      assert.deepEqual(counts, capture ? [String(total), '0', String(total), '0'] : []);
      const expectedVolume = index === 0
        ? ['2.22874340043754688 RBLX', '111.272399 USDG']
        : ['381.676799725922803046 RBLX', '18560.69548 USDG'];
      const volumes = (await row.locator('td').allTextContents()).filter(text => / (?:RBLX|USDG)$/.test(text));
      assert.deepEqual(volumes, capture ? expectedVolume : []);
    }
    if (capture) {
      await page.locator('#lp-lower').fill('45');
      await page.locator('#lp-upper').fill('55');
      assert.equal(await page.locator('#lp-comparison').isVisible(), false);
      await compare();
      await rows.first().filter({hasText: /complete/i}).waitFor();
      assert.deepEqual((await rows.first().locator('td').allTextContents()).filter(text => /^\d+$/.test(text)), ['1', '1', '0', '0']);
    }
    await page.locator('#lp-presets button').first().click();
    assert.equal(await page.locator('#lp-event').inputValue(), '');
    await openMarket(page, 'TTWO');
    await page.locator('#lp-events-status').getByText(/No confirmed filing events/).waitFor();
    console.log(`PASS SEC filing source, both UTC windows, ${capture ? 'covered counts and samples' : 'unknown sample'}, manual reset, and token isolation`);
  } finally { await browser.close(); }
})().catch(error => {console.error(error); process.exitCode = 1;});
