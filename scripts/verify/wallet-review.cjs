// Browser acceptance with a controlled EIP-1193 provider and archived quote responses.
const { chromium } = require('node:module').createRequire(require.resolve('../../frontend/package.json'))('@playwright/test');
const archivedQuoteBook = require('./archived-quote-book.cjs');
const assert = require('node:assert/strict');
const sell = require('../../docs/project/snapshots/2026-12-08-rblx-usdg-v4-quote-previews.json')[1].response;
const v3 = require('../../docs/project/snapshots/2026-12-08-rblx-usdg-v3-quote-previews.json')[1];

async function verifyArchivedReads() {
  const {allowances, receipt} = await import('../../frontend/src/features/wallet/diagnostics.mjs');
  const owner = `0x${'a'.repeat(40)}`, hash = `0x${'3'.repeat(64)}`, blockHash = `0x${'5'.repeat(64)}`;
  let status = null;
  const rpc = async (method, params) => {
    switch (method) {
      case 'eth_getBlockByNumber': return {number: '0x5', timestamp: '0x6', hash: blockHash};
      case 'eth_call': return '0x' + '0'.repeat(params[0].data.startsWith('0x927da105') ? 192 : 64);
      case 'eth_getTransactionByHash': return {from: owner, hash, chainId: '0x1237', blockHash: status && blockHash, blockNumber: status && '0x5'};
      case 'eth_getTransactionReceipt': return status && {from: owner, transactionHash: hash, status, blockNumber: '0x5', blockHash};
      default: throw new Error(`Unexpected wallet method ${method}`);
    }
  };
  assert.match(await allowances(rpc, sell, owner), /expired/);
  for (const [value, label] of [[null, /Pending/], ['0x0', /failed/], ['0x1', /success/]]) {
    status = value;
    assert.match(await receipt(rpc, hash, owner), label);
  }
}

async function verify(page) {
  await page.addInitScript(() => {
    window.walletCalls = [];
    window.ethereum = {request: async ({method}) => {
      window.walletCalls.push(method);
      throw new Error(`Unexpected wallet method ${method}`);
    }};
  });
  await archivedQuoteBook(page, [v3.pool, sell.poolId], {localFork: false, mainnetExecution: false});
  await page.route('**/pools/*/quote?**', route => route.fulfill({json: route.request().url().includes('/v4/') ? sell : v3}));
  await page.goto((process.env.STOCKDESK_URL || 'http://127.0.0.1:3000') + '/market/4663/' + sell.tokenIn.address);
  await page.locator('#trade-direction').selectOption('SELL');
  await page.locator('#trade-amount').fill('1'); await page.locator('#trade-slippage').fill('50');
  await page.locator('#trade-refresh').click(); await page.locator('[id^=trade-pool-v4]').check();
  await page.locator('#trade-review-button').click();
  const review = page.locator('#trade-review');
  await review.getByText('Minimum receive', {exact: true}).waitFor();
  assert((await review.innerText()).includes(sell.poolId));
  assert.equal(await review.locator('[data-wallet-panel]').count(), 0);
  assert.deepEqual(await page.evaluate(() => window.walletCalls), []);
  await page.locator('#trade-amount').fill('2');
  assert.equal(await review.count(), 0);
}
(async () => {
  const browser = await chromium.launch({channel: 'chrome'});
  try { await verifyArchivedReads(); await verify(await browser.newPage()); console.log('Wallet review checks passed.'); }
  finally { await browser.close(); }
})().catch(error => {console.error(error); process.exitCode = 1;});
