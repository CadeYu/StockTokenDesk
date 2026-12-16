const assert = require('node:assert/strict');
const {chromium} = require(require.resolve('playwright', {paths: [__dirname + '/../../frontend']}));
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
    assert.ok(book.routes.length > 0);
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
