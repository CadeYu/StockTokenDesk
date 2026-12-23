const assert = require('node:assert/strict');
const {chromium} = require(require.resolve('playwright', {paths: [__dirname + '/../../frontend']}));
const {readFileSync} = require('node:fs');
const {gunzipSync} = require('node:zlib');
const inventory = JSON.parse(gunzipSync(readFileSync(require.resolve('../../backend/src/main/resources/trading/rhj-usdg-pools.json.gz'))));
const capture = JSON.parse(gunzipSync(readFileSync(process.env.POOL_ACTIVITY_SNAPSHOT || require.resolve('../../backend/src/main/resources/trading/pool-activity.json.gz'))));
const url = process.env.STOCKDESK_URL || 'http://127.0.0.1:3000';
async function json(path) {
  const response = await fetch(url + path);
  assert.equal(response.status, 200);
  return response.json();
}
(async () => {
  const directory = await json('/api/catalog');
  const discovery = await json('/historical-pools.json');
  const counts = {v3: 0, v4Only: 0};
  for (const token of directory.candidates) {
    assert.equal(discovery.tokens[token.contractAddress].uid, token.rhjUid);
    const book = await json(`/api/chains/${token.chainId}/tokens/${token.contractAddress}/quote-routes`);
    assert.equal(book.stock.address, token.contractAddress);
    const expected = inventory.routes.filter(pool => pool.stock.address === token.contractAddress);
    const identity = pool => `${pool.protocol}/${pool.poolId}`;
    assert.deepEqual(book.routes.map(identity).sort(), expected.map(identity).sort(), token.ticker);
    const window = await json(`/api/chains/${token.chainId}/tokens/${token.contractAddress}/pool-activity?window=24h`);
    assert.equal(window.endTime, capture.endTime);
    assert.deepEqual(window.coverage, capture.coverage.slice(-24));
    const series = capture.pools.filter(row => row.token === token.contractAddress)
      .map(row => ({poolId: row.poolId, volumeRaw: row.volumeRaw.slice(-24), swapCount: row.swapCount.slice(-24)}))
      .filter(row => row.swapCount.some(count => count > 0));
    assert.deepEqual(window.pools, series, token.ticker);
    assert.equal(book.mainnetExecution, false);
    counts[book.routes.some(route => route.protocol === 'v3') ? 'v3' : 'v4Only']++;
  }
  assert.equal(directory.candidates.length, 205);
  const browser = await chromium.launch({channel: 'chrome'});
  try {
    const page = await browser.newPage();
    for (const symbol of ['NVDA', 'ORCL']) {
      const token = directory.candidates.find(t => t.ticker === symbol);
      await page.goto(`${url}/market/${token.chainId}/${token.contractAddress}`);
      await page.getByText('Uniswap V3 pools created').waitFor();
      await page.locator('#trade form').waitFor();
    }
  } finally { await browser.close(); }
  console.log('Verified catalog route books and market pages', counts);
})().catch(error => { console.error(error); process.exitCode = 1; });
