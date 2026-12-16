// Browser acceptance with a controlled EIP-1193 provider and archived quote responses.
const { chromium } = require('node:module').createRequire(require.resolve('../../frontend/package.json'))('@playwright/test');
const assert = require('node:assert/strict');
const sell = require('../../docs/project/snapshots/2026-12-08-rblx-usdg-v4-quote-previews.json')[1].response;
const v3 = require('../../docs/project/snapshots/2026-12-08-rblx-usdg-v3-quote-previews.json')[1];

async function verify(page) {
  await page.addInitScript(() => {
    const events = new Map();
    const state = window.testWallet = {account: null, chain: '0x1', rejected: true, receipt: null, calls: []};
    const owner = '0x' + 'a'.repeat(40);
    window.ethereum = {
      on(event, listener) { events.set(event, listener); },
      removeListener(event) { events.delete(event); },
      async request({method, params}) {
        state.calls.push(method);
        switch (method) {
          case 'eth_accounts': return state.account ? [state.account] : [];
          case 'eth_chainId': return state.chain;
          case 'eth_requestAccounts':
            if (state.rejected) throw Object.assign(new Error('Rejected'), {code: 4001});
            state.account = owner; return [owner];
          case 'wallet_switchEthereumChain': state.chain = params[0].chainId; return null;
          case 'eth_getBlockByNumber': return {number: '0x5', timestamp: '0x6', hash: '0x' + '5'.repeat(64)};
          case 'eth_call': return '0x' + '0'.repeat(params[0].data.startsWith('0x927da105') ? 192 : 64);
          case 'eth_getTransactionByHash': return {from: owner, hash: params[0], chainId: state.chain, blockHash: state.receipt ? '0x' + '5'.repeat(64) : null, blockNumber: state.receipt ? '0x5' : null};
          case 'eth_getTransactionReceipt': return state.receipt && {from: owner, transactionHash: params[0], status: state.receipt, blockNumber: '0x5', blockHash: '0x' + '5'.repeat(64)};
          default: throw new Error('Unexpected wallet method ' + method);
        }
      }
    };
  });
  await page.route('**/quote-routes', async route => {
    const response = await route.fetch();
    assert(response.ok(), 'Expected a route book from the local API');
    await route.fulfill({json: {...await response.json(), localFork: false, mainnetExecution: false}});
  });
  await page.route('**/pools/*/quote?**', route => route.fulfill({json: route.request().url().includes('/v4/') ? sell : v3}));
  await page.goto((process.env.STOCKDESK_URL || 'http://127.0.0.1:3000') + '/market/4663/' + sell.tokenIn.address);
  await page.locator('#trade-direction').selectOption('SELL');
  await page.locator('#trade-amount').fill('1'); await page.locator('#trade-slippage').fill('50');
  await page.locator('#trade-refresh').click(); await page.locator('[id^=trade-pool-v4]').check();
  await page.locator('#trade-review-button').click();
  const field = name => page.locator(`[data-wallet-${name}]`);
  const text = (name, part) => field(name).filter({hasText: part}).waitFor();
  await field('connect').click(); await text('status', 'rejected');
  await page.evaluate(() => { window.testWallet.rejected = false; });
  await field('connect').click(); await text('status', 'Wrong chain');
  await field('switch').click(); await text('allowance', 'expired');
  await field('hash').fill('0x' + '3'.repeat(64));
  for (const [receipt, label] of [[null, 'Pending'], ['0x0', 'failed'], ['0x1', 'success']]) {
    await page.evaluate(value => { window.testWallet.receipt = value; }, receipt);
    await field('lookup').click(); await text('receipt', label);
  }
  await text('index', 'unknown');
  assert(!(await page.evaluate(() => window.testWallet.calls)).some(method => /sign|send/i.test(method)));
  await page.locator('#trade-amount').fill('2'); assert(await field('connect').count() === 0);
}
(async () => {
  const browser = await chromium.launch({channel: 'chrome'});
  try { await verify(await browser.newPage()); console.log('Wallet review checks passed.'); }
  finally { await browser.close(); }
})().catch(error => {console.error(error); process.exitCode = 1;});
