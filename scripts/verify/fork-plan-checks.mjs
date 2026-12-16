import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import {checkedSwap, checkFreshness} from '../../frontend/src/features/wallet/execution.mjs';
const fixture = JSON.parse(await readFile(new URL('../../docs/project/snapshots/2026-12-07-rblx-usdg-routes.json', import.meta.url)));
for (const row of fixture.rows.filter(r => r.simulation)) {
  const v3 = row.protocol === 'v3', buy = row.direction === 'buy';
  const [usd, stock] = fixture.assets;
  const tx = row.simulation.calls.at(-3), owner = tx.from;
  const quote = {kind: v3 ? 'V3_EXACT_INPUT_PREVIEW' : 'V4_EXACT_INPUT_PREVIEW', tokenIn: buy ? usd : stock,
    tokenOut: buy ? stock : usd, feePips: row.fee, amountInRaw: row.amountIn, minimumOutRaw: row.simulation.minOut,
    poolId: row.pool, poolKey: {currency0: usd.address, currency1: stock.address, tickSpacing: row.spacing, feePips: row.fee, hooks: '0x' + '0'.repeat(40)}};
  const plan = {quote, signingChainId: 31337, account: owner, recipient: owner, deadline: fixture.timestamp + 600,
    spender: v3 ? tx.to : '0x000000000022d473030f116ddee9f6b43ac78ba3', transaction: {...tx, chainId: '0x7a69', value: '0x0'}};
  assert.equal(checkedSwap(plan, quote, owner, 31337).data, tx.data);
  for (const patch of [{data: tx.data + '00'}, {to: owner}, {value: '0x1'}, {chainId: '0x1237'}]) {
    assert.throws(() => checkedSwap({...plan, transaction: {...plan.transaction, ...patch}}, quote, owner, 31337));
  }
}
const plan = {quote: {blockNumber: 12, blockHash: fixture.blockHash}, ttlSeconds: 30, deadline: 130, maxBlockLag: 2};
const anchor = {number: '0xc', timestamp: '0x64', hash: fixture.blockHash};
const head = {number: '0xe', timestamp: '0x81'};
checkFreshness(plan, anchor, head, 29999);
assert.throws(() => checkFreshness(plan, anchor, head, 30000));
assert.throws(() => checkFreshness(plan, anchor, {...head, timestamp: '0x82'}, 1));
assert.throws(() => checkFreshness(plan, anchor, {...head, number: '0xf'}, 1));
assert.throws(() => checkFreshness(plan, {...anchor, hash: '0x00'}, head, 1));
for (const timestamp of [null, false, '', '0x60']) {
  assert.throws(() => checkFreshness(plan, anchor, {...head, timestamp}, 1));
}
assert.throws(() => checkFreshness(plan, {...anchor, number: '0xd'}, head, 1));
console.log('Frozen router calls, altered transactions, expiry, block lag and reorg checks passed.');
