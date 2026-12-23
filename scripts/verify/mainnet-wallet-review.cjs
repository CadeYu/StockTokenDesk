// Independent frontend with fixture API responses and an in-memory wallet.
const assert = require('node:assert/strict');
const frontend = require('node:module').createRequire(require.resolve('../../frontend/package.json'));
const { chromium } = frontend('@playwright/test');
const { Interface } = frontend('ethers');
const [, quote] = require('../../docs/project/snapshots/2026-12-08-rblx-usdg-v3-quote-previews.json');

const origin = new URL(process.env.STOCKDESK_URL || 'http://127.0.0.1:3000').origin;
assert.equal(new URL(origin).hostname, '127.0.0.1');
const owner = '0x' + 'a'.repeat(40);
const router = '0xcaf681a66d020601342297493863e78c959e5cb2';
const endpoint = '/api/mainnet/execution-plans';
const planId = '00000000-0000-4000-8000-000000000001';
const chain = '0x' + quote.chainId.toString(16);
const hash = '0x' + '3'.repeat(64);
const planRequest = {account: owner, protocol: 'v3', pool: quote.pool, direction: quote.direction,
  amountInRaw: quote.amountInRaw, slippageBps: quote.slippageBps};

function makePlan(timestamp) {
  const deadline = timestamp + 120;
  const abi = new Interface(['function multicall(uint256,bytes[])',
    'function exactInputSingle((address,address,uint24,address,uint256,uint256,uint160))']);
  const swap = abi.encodeFunctionData('exactInputSingle', [[quote.tokenIn.address, quote.tokenOut.address,
    quote.feePips, owner, quote.amountInRaw, quote.minimumOutRaw, 0]]);
  return {planId, signingChainId: quote.chainId, account: owner, recipient: owner, spender: router, quote,
    deadline, ttlSeconds: 120, maxBlockLag: 3, transaction: {from: owner, to: router, chainId: chain,
      value: '0x0', data: abi.encodeFunctionData('multicall', [deadline, [swap]])}};
}

function installWallet({owner, chain, hash, block, scenario}) {
  window.mockSends = [];
  window.ethereum = {async request({method, params}) {
    switch (method) {
      case 'eth_accounts': case 'eth_requestAccounts': return [owner];
      case 'eth_chainId': return chain;
      case 'eth_getBlockByNumber': return {...block, transactions: [hash]};
      case 'eth_getBalance': return '0x100000000';
      case 'eth_estimateGas': return '0x5208';
      case 'eth_gasPrice': return '0x1';
      case 'eth_call': return '0x' + 'f'.repeat(64);
      case 'eth_getTransactionCount': return '0x2';
      case 'eth_getTransactionByHash': {
        if (!window.mockMined) return null;
        const tx = window.mockSends.at(-1);
        return {...tx, hash, input: tx.data, blockNumber: block.number, blockHash: block.hash};
      }
      case 'eth_getTransactionReceipt': return {transactionHash: hash, from: owner, to: window.mockSends.at(-1).to,
        blockHash: block.hash, blockNumber: block.number, status: '0x1', gasUsed: '0x7b', effectiveGasPrice: '0x1', logs: []};
      case 'eth_sendTransaction':
        window.mockSends.push(params[0]);
        if (scenario === 'refused') throw Object.assign(new Error('Rejected'), {code: 4001});
        return hash;
      default: throw new Error('Unexpected mock RPC: ' + method);
    }
  }};
}

async function verify(browser, scenario) {
  const page = await browser.newPage({serviceWorkers: 'block'});
  page.setDefaultTimeout(8000);
  const timestamp = Math.floor(Date.now() / 1000);
  const plan = makePlan(timestamp);
  const requests = [], rechecks = [];
  let catalogAvailable = false;
  const sends = () => page.evaluate(() => window.mockSends);
  try {
    await page.addInitScript(installWallet, {owner, chain, hash, scenario, block: {hash: quote.blockHash,
      number: '0x' + quote.blockNumber.toString(16), timestamp: '0x' + timestamp.toString(16)}});
    await page.route('**/*', async route => {
      const request = route.request();
      const url = new URL(request.url());
      if (url.origin !== origin) return route.abort();
      const pathname = url.pathname;
      if (request.method() === 'POST') {
        if (pathname === endpoint) {
          requests.push(request.postDataJSON());
          if (scenario === 'ineligible') return route.fulfill({status: 403, json: {code: 'ACCOUNT_INELIGIBLE', requestId: 'plan-1'}});
          return route.fulfill({json: plan});
        }
        if (pathname === `${endpoint}/${planId}/recheck`) {
          rechecks.push(request.postDataJSON());
          assert.deepEqual(await sends(), [], 'Wallet called before final recheck response');
          return scenario === 'denied' ? route.fulfill({status: 409, json: {code: 'MAINNET_PLAN_CONFLICT', requestId: 'sign-1'}}) : route.fulfill({status: 204});
        }
        return route.abort();
      }
      if (request.method() !== 'GET') return route.abort();
      if (pathname.startsWith('/api/catalog/')) {
        if (!catalogAvailable) {
          return route.fulfill({status: 503, body: 'Unavailable', headers: {'X-Request-Id': 'catalog-1'}});
        }
        return route.fulfill({json: {status: 'FOUND', observedDate: '2026-12-08', candidates: [{chainId: quote.chainId,
          contractAddress: quote.tokenIn.address, rhjUid: 'fixture', ticker: 'RBLX', tokenName: 'Roblox', mappingStatus: 'REVIEW_REQUIRED'}]}});
      }
      if (pathname.endsWith('/swap-index')) return route.fulfill({status: 503, json: {code: 'DATABASE_UNAVAILABLE', requestId: 'index-1'}});
      if (pathname.endsWith('/events')) return route.fulfill({status: 503, json: {detail: 'Event source unavailable', requestId: 'event-1'}});
      if (pathname.endsWith('/range-analysis/time')) return route.fulfill({status: 400, json: {code: 'BAD_REQUEST', requestId: 'range-1'}});
      if (pathname.endsWith('/quote-routes')) return route.fulfill({json: {localFork: false, mainnetExecution: true,
        chainId: quote.chainId, stock: quote.tokenIn, settlement: quote.tokenOut, routes: [{protocol: 'v3',
          poolId: quote.pool, quoteSupported: true, executionReviewed: true, quoter: quote.quoter, feePips: quote.feePips},
          {protocol: 'v4', poolId: hash, quoteSupported: true, executionReviewed: true, quoter: quote.quoter, feePips: 100}]}});
      if (pathname.includes('/v4/')) return route.fulfill({status: 422, json: {code: 'INSUFFICIENT_LIQUIDITY', detail: 'Other detail', requestId: 'pool-1'}});
      if (pathname.endsWith('/quote')) return route.fulfill({json: quote});
      if (pathname.startsWith('/api/')) return route.abort();
      return route.continue();
    });
    await page.goto(`${origin}/market/${quote.chainId}/${quote.tokenIn.address}`);
    const retry = page.getByRole('alert').filter({hasText: 'Request ID: catalog-1'}).getByRole('button', {name: 'Retry'});
    await retry.waitFor();
    catalogAvailable = true;
    await retry.click();
    await page.locator('#lp-events-status').filter({hasText: 'Request ID: event-1'}).waitFor();
    await page.locator('#trade-direction').selectOption('SELL');
    await page.locator('#trade-amount').fill('1');
    await page.locator('#trade-slippage').fill('50');
    await page.locator('#trade-refresh').click();
    await page.getByText(/INSUFFICIENT_LIQUIDITY.*smaller amount.*Request ID: pool-1/).waitFor();
    assert(await page.locator('[id^=trade-pool-v4]').isDisabled());
    await page.locator('[id^=trade-pool-v3]').check();
    await page.locator('#lp-pool').selectOption(quote.pool);
    await page.locator('#lp-presets').getByRole('button', {name: '1h'}).click();
    await page.locator('#lp-lower').fill('60'); await page.locator('#lp-upper').fill('70');
    await page.locator('#lp-submit').click();
    await page.locator('#lp-result').filter({hasText: 'Request ID: range-1'}).waitFor();
    await page.locator('#trade-review-button').click();
    await page.getByRole('heading', {name: 'Mainnet execution / 4663', exact: true}).waitFor();
    await page.getByRole('button', {name: 'Connect and request plan'}).click();
    if (scenario === 'ineligible') {
      await page.getByRole('status').filter({hasText: /Check eligibility.*Request ID: plan-1/}).waitFor();
      assert.deepEqual(requests, [planRequest]);
      assert.deepEqual(rechecks, []);
      assert.deepEqual(await sends(), []);
      console.log('Ineligible plan: zero rechecks and mock sends.');
      return;
    }
    const confirm = page.getByRole('button', {name: 'Confirm reviewed swap'});
    await confirm.waitFor();
    assert.deepEqual(requests, [planRequest]);
    assert.deepEqual(rechecks, []);
    assert.deepEqual(await sends(), []);
    await confirm.click();
    const status = {denied: 'Request ID: sign-1', accepted: `Pending confirmation: ${hash}`,
      refused: 'Wallet request rejected'}[scenario];
    await page.getByRole('status').filter({hasText: status}).waitFor();
    assert.deepEqual(rechecks, [{account: owner, chainId: quote.chainId}]);
    const submitted = await sends();
    assert.deepEqual(submitted, scenario === 'denied' ? [] : [{...plan.transaction, nonce: '0x2'}]);
    if (scenario === 'accepted') {
      await page.evaluate(() => { window.mockMined = true; });
      await page.getByRole('button', {name: 'Check receipt', exact: true}).click();
      await page.getByRole('status').filter({hasText: /Receipt success:.*Gas: 123 wei.*Index status unknown.*Request ID: index-1/}).waitFor();
    }
    console.log(`${scenario}: rechecks=${rechecks.length}, mock sends=${submitted.length}, ${status}`);
  } catch (error) {
    console.error(scenario, await page.locator('#trade-panel').textContent({timeout: 1000}).catch(() => 'Market unavailable'));
    throw error;
  } finally { await page.close(); }
}

(async () => {
  const browser = await chromium.launch({channel: 'chrome'});
  try { for (const scenario of ['ineligible', 'denied', 'accepted', 'refused']) await verify(browser, scenario); }
  finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
