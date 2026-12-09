// Run against the local market server with Playwright and ethers v6 on NODE_PATH.
const assert = require('node:assert/strict');
const path = require('node:path');
const { chromium } = require('playwright');
const { Interface } = require('ethers');
const [, quote] = require('../../docs/project/snapshots/2026-12-08-rblx-usdg-v3-quote-previews.json');

const origin = 'http://127.0.0.1:18109';
const assets = path.resolve(__dirname, '../../backend/src/main/resources/static');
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
      case 'eth_getBlockByNumber': return block;
      case 'eth_getBalance': return '0x100000000';
      case 'eth_estimateGas': return '0x5208';
      case 'eth_gasPrice': return '0x1';
      case 'eth_call': return '0x' + 'f'.repeat(64);
      case 'eth_getTransactionCount': return '0x2';
      case 'eth_getTransactionByHash': return null;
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
          return route.fulfill({json: plan});
        }
        if (pathname === `${endpoint}/${planId}/recheck`) {
          rechecks.push(request.postDataJSON());
          assert.deepEqual(await sends(), [], 'Wallet called before final recheck response');
          return route.fulfill({status: scenario === 'denied' ? 409 : 204});
        }
        return route.abort();
      }
      if (request.method() !== 'GET') return route.abort();
      if (pathname.endsWith('.js')) return route.fulfill({path: path.join(assets, pathname), contentType: 'text/javascript'});
      if (pathname.endsWith('/quote-routes')) return route.fulfill({json: {localFork: false, mainnetExecution: true,
        chainId: quote.chainId, stock: quote.tokenIn, settlement: quote.tokenOut, routes: [{protocol: 'v3',
          poolId: quote.pool, quoter: quote.quoter, feePips: quote.feePips}]}});
      if (pathname.endsWith('/quote')) return route.fulfill({json: quote});
      return route.continue();
    });
    await page.goto(`${origin}/#market/${quote.chainId}/${quote.tokenIn.address}`);
    await page.locator('#trade-direction').selectOption('SELL');
    await page.locator('#trade-amount').fill('1');
    await page.locator('#trade-slippage').fill('50');
    await page.locator('#trade-refresh').click();
    await page.locator('[id^=trade-pool-v3]').check();
    await page.locator('#trade-review-button').click();
    await page.getByRole('heading', {name: 'Mainnet execution / 4663', exact: true}).waitFor();
    await page.getByRole('button', {name: 'Connect and request plan'}).click();
    const confirm = page.getByRole('button', {name: 'Confirm reviewed swap'});
    await confirm.waitFor();
    assert.deepEqual(requests, [planRequest]);
    assert.deepEqual(rechecks, []);
    assert.deepEqual(await sends(), []);
    await confirm.click();
    const status = {denied: 'Signing checks did not pass', accepted: `Pending confirmation: ${hash}`,
      refused: 'Wallet request rejected'}[scenario];
    await page.getByRole('status').filter({hasText: status}).waitFor();
    assert.deepEqual(rechecks, [{account: owner, chainId: quote.chainId}]);
    const submitted = await sends();
    assert.deepEqual(submitted, scenario === 'denied' ? [] : [{...plan.transaction, nonce: '0x2'}]);
    console.log(`${scenario}: rechecks=${rechecks.length}, mock sends=${submitted.length}, ${status}`);
  } catch (error) {
    console.error(scenario, await page.locator('#trade-panel').textContent({timeout: 1000}).catch(() => 'Market unavailable'));
    throw error;
  } finally { await page.close(); }
}

(async () => {
  const browser = await chromium.launch({channel: 'chrome'});
  try { for (const scenario of ['denied', 'accepted', 'refused']) await verify(browser, scenario); }
  finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
