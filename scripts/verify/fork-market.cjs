// Drive the normal market page against a disposable local Anvil fork and the local-fork API.
const assert = require('node:assert/strict');
const frontend = require('node:module').createRequire(require.resolve('../../frontend/package.json'));
const { chromium } = frontend('@playwright/test');
const { Interface, JsonRpcProvider, formatUnits, toQuantity } = frontend('ethers');
const rblx = require('../../docs/project/snapshots/2026-12-07-rblx-usdg-routes.json');
const ttwo = require('../../docs/project/snapshots/2026-12-08-ttwo-usdg-route.json');
const endpoint = new URL(process.env.FORK_RPC_URL);
const site = new URL(process.env.STOCKDESK_URL || 'http://127.0.0.1:3000');
for (const url of [endpoint, site]) {
  assert.equal(url.protocol, 'http:');
  assert.equal(url.hostname, '127.0.0.1');
}
const walletMethods = new Set(['eth_accounts', 'eth_chainId', 'eth_getBlockByNumber', 'eth_call',
  'eth_getBalance', 'eth_estimateGas', 'eth_gasPrice', 'eth_getTransactionCount',
  'eth_getTransactionByHash', 'eth_getTransactionReceipt', 'eth_sendTransaction']);
const provider = new JsonRpcProvider(endpoint.href);
const rpc = (method, params = []) => provider.send(method, params);
const pause = require('node:timers/promises').setTimeout;
const erc = new Interface(['function transfer(address,uint256)', 'function balanceOf(address) returns (uint256)']);
async function run() {
  assert.equal(await rpc('eth_chainId'), '0x7a69');
  assert.match(await rpc('web3_clientVersion'), /anvil/i);
  assert.equal((await rpc('eth_getBlockByNumber', ['latest', false])).hash, rblx.blockHash);
  const [owner] = await rpc('eth_accounts');
  const browser = await chromium.launch({channel: 'chrome'});
  try {
    for (const {sample, row} of [ttwo, rblx].flatMap(sample => sample.rows.map(row => ({sample, row})))) {
      const snapshot = await rpc('evm_snapshot');
      const page = await browser.newPage({serviceWorkers: 'block'});
      page.setDefaultTimeout(90000);
      try {
        const [usd, stock] = sample.assets.map(a => a.address);
        const buy = row.direction === 'buy';
        const input = buy ? usd : stock;
        const output = buy ? stock : usd;
        const market = new URL(`/market/${sample.chainId}/${stock.toLowerCase()}`, site);
        await page.route('**/*', route => new URL(route.request().url()).origin === site.origin ? route.continue() : route.abort());
        await page.exposeBinding('walletRpc', async ({frame}, {method, params}) => {
          assert.equal(frame, page.mainFrame());
          assert.equal(frame.url(), market.href);
          if (method === 'eth_requestAccounts') return [owner];
          assert(walletMethods.has(method), `Unexpected browser RPC: ${method}`);
          if (method === 'eth_sendTransaction') {
            assert.equal(await rpc('eth_chainId'), '0x7a69');
            assert.equal(params[0].from.toLowerCase(), owner.toLowerCase());
            assert.equal(BigInt(params[0].chainId), 31337n);
          }
          return rpc(method, params);
        });
        await page.addInitScript(() => { window.ethereum = {request: window.walletRpc}; });
        await page.goto(market.href);
        await page.locator('#trade-direction').selectOption(row.direction.toUpperCase());
        await page.locator('#trade-amount').fill(formatUnits(row.amountIn, sample.assets[buy ? 0 : 1].decimals)); await page.locator('#trade-slippage').fill('50');
        await page.locator('#trade-refresh').click();
        const pool = page.locator(`#trade-pool-${row.protocol}-${row.pool.toLowerCase()}`);
        if (row.quoteError) {
          await page.getByText(/INSUFFICIENT_LIQUIDITY/).waitFor();
          assert.equal(await pool.isDisabled(), true);
          assert.equal(await page.locator('#trade-review-button').isDisabled(), true);
          console.log(row.protocol, row.direction, 'insufficient liquidity, review disabled');
          continue;
        }
        const donor = row.fundingAccount ?? row.simulation.calls[0].from;
        await rpc('anvil_setBalance', [donor, toQuantity(10n ** 18n)]);
        await rpc('anvil_impersonateAccount', [donor]);
        const transfer = await rpc('eth_sendTransaction', [{from: donor, to: input, data: erc.encodeFunctionData('transfer', [owner, row.amountIn])}]);
        let fundingReceipt;
        for (let i = 0; i < 120 && !fundingReceipt; i++) {
          fundingReceipt = await rpc('eth_getTransactionReceipt', [transfer]);
          if (!fundingReceipt) await pause(500);
        }
        assert.equal(fundingReceipt?.status, '0x1', 'Funding transaction did not succeed');
        await rpc('anvil_stopImpersonatingAccount', [donor]);
        const balance = async () => BigInt(await rpc('eth_call', [{to: output, data: erc.encodeFunctionData('balanceOf', [owner])}, 'latest']));
        const before = await balance();
        await pool.check();
        await page.locator('#trade-review-button').click();
        async function click(label) {
          const target = page.getByRole('button', {name: label, exact: true});
          for (let i = 0; i < 180 && !await target.isVisible(); i++) {
            const pending = page.getByRole('button', {name: 'Check receipt', exact: true});
            if (await pending.isVisible() && await pending.isEnabled()) await pending.click();
            await pause(500);
          }
          await target.click({timeout: 1000});
        }
        let planCount = 0;
        page.on('response', r => { if (r.url().endsWith('/execution-plans') && r.ok()) planCount++; });
        await click('Connect and request plan'); await click('Approve input token');
        if (row.protocol === 'v4') await click('Approve Permit2 spending');
        
        assert.equal(await balance(), before);
        await click('Confirm reviewed swap'); assert.equal(planCount, row.protocol === 'v4' ? 3 : 2);
        for (let i = 0; i < 120 && await page.getByRole('button', {name: 'Check receipt', exact: true}).isVisible(); i++) {
          await page.getByRole('button', {name: 'Check receipt', exact: true}).click(); await pause(500);
        }
        await page.getByRole('status').filter({hasText: 'Receipt success:'}).waitFor();
        assert.equal(await balance() - before, BigInt(row.amountOut));
        await page.reload();
        await page.getByText('Recover last wallet transaction', {exact: true}).click();
        await page.getByRole('button', {name: 'Check last submission'}).click();
        const history = page.locator('#wallet-history [role=status]');
        await history.filter({hasText: 'Receipt success:'}).waitFor();
        assert.match(await history.innerText(), new RegExp(`Received: ${row.amountOut} raw`));
        assert.match(await history.innerText(), /Gas: \d+ wei/);
        console.log(sample.assets[1].symbol, row.protocol, row.direction, planCount, 'plans, received', row.amountOut, 'raw', sample.assets[buy ? 1 : 0].symbol);
      } catch (e) { console.error((await page.locator('#trade-panel').innerText().catch(() => '')).slice(-1700)); throw e; }
      finally { await page.close(); assert.equal(await rpc('evm_revert', [snapshot]), true); }
    }
  } finally { await browser.close(); provider.destroy(); }
}
run().catch(error => { console.error(error); process.exitCode = 1; });
