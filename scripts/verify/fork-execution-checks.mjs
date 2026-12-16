import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import {test} from 'node:test';
import {executionSession} from '../../frontend/src/features/wallet/execution.mjs';

const fixture = JSON.parse(await readFile(new URL('../../docs/project/snapshots/2026-12-07-rblx-usdg-routes.json', import.meta.url)));
const row = fixture.rows.find(row => row.direction === 'sell' && row.protocol === 'v4');
const [usd, stock] = fixture.assets;
const tx = row.simulation.calls.at(-3);
const quote = {kind: 'V4_EXACT_INPUT_PREVIEW', chainId: 4663, tokenIn: stock, tokenOut: usd, poolId: row.pool,
  direction: 'SELL', amountInRaw: row.amountIn, slippageBps: 50, minimumOutRaw: row.simulation.minOut, expectedOutRaw: row.amountOut,
  blockNumber: fixture.blockNumber, blockHash: fixture.blockHash,
  poolKey: {currency0: usd.address, currency1: stock.address, tickSpacing: row.spacing, feePips: row.fee, hooks: '0x' + '0'.repeat(40)}};
const chainId = '0x7a69';
const plan = {quote, signingChainId: 31337, account: tx.from, recipient: tx.from, deadline: fixture.timestamp + 600,
  ttlSeconds: 600, maxBlockLag: 6, spender: '0x000000000022d473030f116ddee9f6b43ac78ba3', transaction: {...tx, chainId, value: '0x0'}};
const hex = value => '0x' + BigInt(value).toString(16);
const word = value => BigInt(value).toString(16).padStart(64, '0');

test('fork V4 refreshes the review after each mined approval and requires separate confirmation', async t => {
  const storage = new Map(), sends = [], hashes = [];
  Object.defineProperty(globalThis, 'sessionStorage', {configurable: true, value: {
    getItem: key => storage.get(key) ?? null, setItem: (key, value) => storage.set(key, value)
  }});
  t.after(() => { delete globalThis.sessionStorage; });
  const block = {number: hex(fixture.blockNumber), hash: fixture.blockHash, timestamp: hex(fixture.timestamp), transactions: hashes};
  const plans = t.mock.method(globalThis, 'fetch', async (url, options) => {
    assert.equal(url, '/api/local-fork/execution-plans');
    assert.equal(JSON.parse(options.body).account, tx.from);
    return Response.json(plan);
  });
  const provider = {async request({method, params}) {
    switch (method) {
      case 'eth_accounts': case 'eth_requestAccounts': return [tx.from];
      case 'eth_chainId': return chainId;
      case 'eth_getBlockByNumber': return block;
      case 'eth_call': {
        const selector = params[0].data.slice(0, 10);
        if (selector === '0xdd62ed3e') return '0x' + word(sends.length > 0 ? row.amountIn : 0);
        if (selector === '0x927da105') return '0x' + word(sends.length > 1 ? row.amountIn : 0) + word(plan.deadline) + word(0);
        return '0x' + word(row.amountIn);
      }
      case 'eth_getBalance': return '0xffffff';
      case 'eth_estimateGas': return '0x5208';
      case 'eth_gasPrice': return '0x1';
      case 'eth_getTransactionCount': return hex(sends.length);
      case 'eth_sendTransaction': sends.push(params[0]); hashes.push('0x' + word(sends.length)); return hashes.at(-1);
      case 'eth_getTransactionByHash': return {...sends.at(-1), input: sends.at(-1).data, hash: hashes.at(-1), blockHash: block.hash, blockNumber: block.number};
      case 'eth_getTransactionReceipt': return {transactionHash: hashes.at(-1), from: tx.from, to: sends.at(-1).to, status: '0x1', blockHash: block.hash, blockNumber: block.number};
      default: throw Error(`Unexpected RPC ${method}`);
    }
  }};
  let view;
  const perform = executionSession({selection: quote, validate: () => true, signal: new AbortController().signal, localFork: true, provider, render: value => { view = value; }});
  await perform();
  for (const [i, label] of ['Approve input token', 'Approve Permit2 spending', 'Confirm reviewed swap'].entries()) {
    assert.equal(view.label, label, view.status);
    assert.equal(plans.mock.callCount(), i + 1);
    assert.equal(sends.length, i);
    await perform();
  }
  assert.deepEqual(sends.map(call => call.to.toLowerCase()), [stock.address, plan.spender, tx.to].map(address => address.toLowerCase()));
  assert.equal(sends.at(-1).data, tx.data);
  assert.match(view.status, /Receipt success/);
});
