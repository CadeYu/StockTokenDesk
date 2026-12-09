import assert from 'node:assert/strict';
import {test} from 'node:test';
import {createSubmissionJournal} from '../../backend/src/main/resources/static/wallet-submission.js';

const account = '0x' + '11'.repeat(20);
const router = '0x' + '22'.repeat(20);
const token = '0x' + '33'.repeat(20);
const hash = '0x' + 'aa'.repeat(32);
const blockHash = '0x' + 'bb'.repeat(32);
const transaction = {from: account, to: router, chainId: '0x7a69', value: '0x0', data: '0xabcd'};
const intent = {kind: 'swap', transaction, outputToken: token};
const log = {address: token, blockHash, transactionHash: hash, topics: [
  '0xddf252ad1be2c89b69c2b068fc378daa952ba7f163c4a11628f55a4df523b3ef',
  '0x' + router.slice(2).padStart(64, '0'), '0x' + account.slice(2).padStart(64, '0')],
  data: '0x' + (9007199254740993n).toString(16).padStart(64, '0')};

function fixture() {
  const values = new Map();
  const storage = {getItem: key => values.get(key) ?? null, setItem: (key, value) => values.set(key, value)};
  const mined = {...transaction, hash, input: transaction.data, nonce: '0x8', blockNumber: '0x10', blockHash};
  const receipt = {transactionHash: hash, from: account, to: router, status: '0x1', blockNumber: '0x10', blockHash,
    gasUsed: '0x5208', effectiveGasPrice: '0x3', logs: [log]};
  let sends = 0;
  const calls = {eth_chainId: () => transaction.chainId, eth_getTransactionCount: () => '0x8',
    eth_sendTransaction: ([tx]) => {
      sends++;
      assert.deepEqual(journal.read().intent.transaction, tx);
      assert.equal(journal.read().status, 'uncertain');
      return hash;
    }, eth_getTransactionByHash: () => mined, eth_getTransactionReceipt: () => receipt,
    eth_getBlockByNumber: () => ({number: '0x10', hash: blockHash, transactions: [hash]})};
  const provider = {request: async ({method, params}) => calls[method](params)};
  const open = options => createSubmissionJournal({chainId: 31337, account, provider, storage, timeoutMs: 100, ...options});
  const journal = open();
  return {calls, journal, open, mined, receipt, storage, sends: () => sends};
}

test('persist before send, reload in scope, and recover exact receipt evidence', async () => {
  const f = fixture();
  assert.equal((await f.journal.submit(intent)).status, 'pending');
  assert.equal(f.open({account: router}).read(), null);
  assert.equal(f.open({chainId: 4663}).read(), null);
  const journal = f.open();
  assert.equal(journal.read().hash, hash);
  await assert.rejects(journal.submit(intent), /Resolve/);
  const result = await journal.recover();
  assert.equal(result.status, 'success');
  assert.equal(result.gasUsed, '21000');
  assert.equal(result.gasCostWei, '63000');
  assert.equal(result.receivedRaw, '9007199254740993');
  assert.equal(f.sends(), 1);
});

test('storage failure prevents send and concurrent submits send at most once', async () => {
  const f = fixture();
  await assert.rejects(f.open({storage: {...f.storage, setItem() { throw Error('quota'); }}}).submit(intent), /quota/);
  assert.equal(f.sends(), 0);
  const results = await Promise.allSettled([f.journal.submit(intent), f.open().submit(intent)]);
  assert.equal(results.filter(r => r.status === 'fulfilled').length, 1);
  assert.equal(f.sends(), 1);
});

test('timeout retains intent, accepts late hash and blocks duplicate submission', async () => {
  const f = fixture();
  let finish;
  f.calls.eth_sendTransaction = () => new Promise(resolve => { finish = resolve; });
  assert.equal((await f.open({timeoutMs: 5}).submit(intent)).status, 'uncertain');
  await assert.rejects(f.open().submit(intent), /Resolve/);
  finish(hash);
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(f.open().read().hash, hash);
});

test('manual recovery rejects unknown and mismatching transactions without claiming the hash', async () => {
  const f = fixture();
  f.calls.eth_sendTransaction = () => { throw Error('connection lost'); };
  await f.journal.submit(intent);
  f.calls.eth_getTransactionByHash = () => null;
  await assert.rejects(f.open().recover(hash), /Unknown transaction/);
  for (const patch of [{from: router}, {to: account}, {value: '0x2'}, {input: '0xab'}, {nonce: '0x7'}, {chainId: '0x1'}]) {
    f.calls.eth_getTransactionByHash = () => ({...f.mined, ...patch});
    await assert.rejects(f.open().recover(hash), /match/);
  }
  assert.equal(f.open().read().hash, null);
  f.calls.eth_getTransactionByHash = () => f.mined;
  assert.equal((await f.open().recover(hash)).status, 'success');
});

test('receipt disappears or moves off canonical chain, then is mined with a failed status', async () => {
  const f = fixture();
  await f.journal.submit(intent);
  await f.journal.recover();
  const canonical = f.calls.eth_getBlockByNumber;
  f.calls.eth_getBlockByNumber = () => ({...canonical(), hash});
  assert.equal((await f.journal.recover()).receivedRaw, null);
  f.calls.eth_getTransactionReceipt = () => null;
  const pending = await f.open().recover();
  assert.equal(pending.status, 'pending');
  assert.equal(pending.gasCostWei, null);
  f.calls.eth_getBlockByNumber = canonical;
  f.calls.eth_getTransactionReceipt = () => ({...f.receipt, status: '0x0'});
  const failed = await f.open().recover();
  assert.equal(failed.status, 'failed');
  assert.equal(failed.gasCostWei, '63000');
  assert.equal(failed.receivedRaw, null);
});

test('ambiguous transfers, missing gas and unrelated logs remain unknown', async () => {
  const f = fixture();
  await f.journal.submit(intent);
  for (const logs of [[], [log, log], [{...log, removed: true}], [{...log, address: router}], [{...log, transactionHash: blockHash}]]) {
    f.calls.eth_getTransactionReceipt = () => ({...f.receipt, gasUsed: undefined, logs});
    const result = await f.journal.recover();
    assert.equal(result.receivedRaw, null);
    assert.equal(result.gasCostWei, null);
  }
});

test('bad receipt identity, network faults and chain switches preserve the journal', async () => {
  const f = fixture();
  const sent = await f.journal.submit(intent);
  f.calls.eth_getTransactionReceipt = () => ({...f.receipt, transactionHash: blockHash});
  await assert.rejects(f.journal.recover(), /identity/);
  f.calls.eth_getTransactionByHash = () => { throw Error('RPC unavailable'); };
  await assert.rejects(f.journal.recover(), /RPC unavailable/);
  f.calls.eth_chainId = () => '0x1';
  await assert.rejects(f.journal.recover(), /chain changed/);
  assert.deepEqual(f.journal.read(), sent);
});

test('explicit rejection allows a fresh user submission', async () => {
  const f = fixture();
  const send = f.calls.eth_sendTransaction;
  f.calls.eth_sendTransaction = () => { throw Object.assign(Error('declined'), {code: 4001}); };
  assert.equal((await f.journal.submit(intent)).status, 'rejected');
  f.calls.eth_sendTransaction = send;
  assert.equal((await f.journal.submit({kind: 'approval', transaction})).status, 'pending');
  assert.equal((await f.journal.recover()).receivedRaw, null);
});

test('final UI checks see the nonce lookup complete and gate persistence and sending', async () => {
  const f = fixture();
  const events = [];
  f.calls.eth_getTransactionCount = () => { events.push('nonce'); return '0x8'; };
  let release;
  const gate = new Promise(resolve => { release = resolve; });
  let entered;
  const checking = new Promise(resolve => { entered = resolve; });
  const sent = f.journal.submit({...intent, async beforeSend() {
    events.push('check');
    entered();
    await gate;
  }});
  await checking;
  assert.deepEqual(events, ['nonce', 'check']);
  assert.equal(f.open().read(), null);
  assert.equal(f.sends(), 0);
  release();
  assert.equal((await sent).status, 'pending');
  assert.equal(f.sends(), 1);
});

test('a failed final check preserves the prior receipt and propagates the original error', async () => {
  const f = fixture();
  await f.journal.submit(intent);
  const prior = await f.journal.recover();
  const expired = Error('Quote expired');
  await assert.rejects(f.journal.submit({...intent, async beforeSend() { throw expired; }}), e => e === expired);
  assert.deepEqual(f.open().read(), prior);
  assert.equal(f.sends(), 1);
});
