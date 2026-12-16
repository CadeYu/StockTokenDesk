const assert = require('node:assert/strict');
const fs = require('node:fs');
const { createServer } = require('node:http');
const { spawn } = require('node:child_process');
const { setTimeout: delay } = require('node:timers/promises');
const frontend = require('node:module').createRequire(require.resolve('../../frontend/package.json'));
const { AbiCoder, Interface, IpcSocketProvider, ZeroAddress, toQuantity, id } = frontend('ethers');
const sample = require('../../docs/project/snapshots/2026-12-07-rblx-usdg-routes.json');
const deployments = require('../../docs/project/snapshots/2026-12-07-pool-evidence/official-deployments.json');
const address = name => deployments.data.records.find(r => r.chainId === sample.chainId && r.contract === name).address;
const abi = AbiCoder.defaultAbiCoder();
const keyType = '(address,address,uint24,int24,address)';
const deadline = sample.timestamp + 600;

function encode(signature, args) {
  const iface = new Interface(['function ' + signature]);
  return iface.encodeFunctionData(iface.fragments[0], args);
}

function routerData(row, input, output, recipient, minimum) {
  const amount = BigInt(row.amountIn);
  if (row.protocol === 'v3') {
    const inner = encode('exactInputSingle((address,address,uint24,address,uint256,uint256,uint160))',
      [[input, output, row.fee, recipient, amount, minimum, 0]]);
    return encode('multicall(uint256,bytes[])', [deadline, [inner]]);
  }
  const key = [...sample.assets.map(a => a.address), row.fee, row.spacing, ZeroAddress];
  const swap = abi.encode([`(${keyType},bool,uint128,uint128,uint256,bytes)`],
    [[key, row.direction === 'buy', amount, minimum, 0, '0x']]);
  const settle = abi.encode(['address', 'uint256'], [input, amount]);
  const take = abi.encode(['address', 'uint256'], [output, minimum]);
  const actions = abi.encode(['bytes', 'bytes[]'], ['0x060c0f', [swap, settle, take]]);
  return encode('execute(bytes,bytes[],uint256)', ['0x10', [actions], deadline]);
}

async function exercise(rpc, row, wallet) {
  const buy = row.direction === 'buy';
  const v3 = row.protocol === 'v3';
  const [usd, stock] = sample.assets.map(a => a.address);
  const [input, output] = buy ? [usd, stock] : [stock, usd];
  const router = address(v3 ? 'SwapRouter02' : 'UniversalRouter');
  const spender = v3 ? router : address('Permit2');
  const amount = BigInt(row.amountIn);
  const key = [usd, stock, row.fee, row.spacing, ZeroAddress];
  const quoteData = v3 ? encode('quoteExactInputSingle((address,address,uint256,uint24,uint160))', [[input, output, amount, row.fee, 0]])
    : encode(`quoteExactInputSingle((${keyType},bool,uint128,bytes))`, [[key, buy, amount, '0x']]);
  const call = (to, data) => rpc('eth_call', [{ from: wallet, to, data }, 'latest']);
  const quote = async () => BigInt((await call(address(v3 ? 'QuoterV2' : 'V4Quoter'), quoteData)).slice(0, 66));
  if (row.quoteError) {
    const frozen = sample.calls.find(c => c.data === quoteData && c.error);
    assert.equal(row.quoteError, 'NotEnoughLiquidity(bytes32)');
    const expected = JSON.parse(frozen.error).data;
    assert.ok(expected.includes(id(row.quoteError).slice(2, 10) + row.pool.slice(2)));
    await assert.rejects(quote, e => (e.data ?? e.info?.error?.data) === expected);
    return { outcome: 'INSUFFICIENT_LIQUIDITY' };
  }
  assert.equal(await quote(), BigInt(row.amountOut));
  const balance = async token => BigInt(await call(token, encode('balanceOf(address)', [wallet])));
  const allowance = async () => BigInt(await call(input, encode('allowance(address,address)', [wallet, spender])));
  const permitAllowance = async () => abi.decode(['uint160', 'uint48', 'uint48'], await call(spender,
    encode('allowance(address,address,address)', [wallet, input, router])));
  let timestamp = sample.timestamp;
  async function send(from, to, data) {
    await rpc('evm_setNextBlockTimestamp', [++timestamp]);
    const hash = await rpc('eth_sendTransaction', [{ from, to, data, gas: '0x4c4b40' }]);
    let receipt;
    for (let i = 0; i < 360 && !receipt; i++) {
      receipt = await rpc('eth_getTransactionReceipt', [hash]);
      if (!receipt) await delay(500);
    }
    assert.ok(receipt, `Timed out waiting for local receipt ${hash}`);
    const tx = await rpc('eth_getTransactionByHash', [hash]);
    assert.equal(tx.from.toLowerCase(), from.toLowerCase());
    assert.equal(tx.to.toLowerCase(), to.toLowerCase());
    assert.equal(tx.input, data);
    assert.equal(BigInt(tx.value), 0n);
    assert.equal(receipt.transactionHash, hash);
    assert.equal(receipt.status, '0x1');
    assert.equal(receipt.blockHash, tx.blockHash);
    return hash;
  }
  const donor = row.simulation.calls[0].from;
  await rpc('anvil_setBalance', [donor, toQuantity(10n ** 18n)]);
  await rpc('anvil_impersonateAccount', [donor]);
  await send(donor, input, encode('transfer(address,uint256)', [wallet, amount]));
  await rpc('anvil_stopImpersonatingAccount', [donor]);
  const beforeIn = await balance(input);
  const beforeOut = await balance(output);
  assert.equal(beforeIn, amount);
  assert.equal(await allowance(), 0n);
  const approvals = [await send(wallet, input, encode('approve(address,uint256)', [spender, amount]))];
  if (!v3) {
    assert.equal((await permitAllowance())[0], 0n);
    approvals.push(await send(wallet, spender, encode('approve(address,address,uint160,uint48)', [input, router, amount, deadline])));
    const [limit, expiry] = await permitAllowance();
    assert.equal(limit, amount);
    assert.equal(expiry, BigInt(deadline));
  }
  assert.equal(await allowance(), amount);
  const quoted = await quote();
  const minimum = quoted * 995n / 1000n;
  const frozenTx = row.simulation.calls.at(-3);
  assert.equal(router.toLowerCase(), frozenTx.to.toLowerCase());
  assert.equal(routerData(row, input, output, frozenTx.from, minimum), frozenTx.data);
  assert.equal(minimum, BigInt(row.simulation.minOut));
  const hash = await send(wallet, router, routerData(row, input, output, wallet, minimum));
  const received = await balance(output) - beforeOut;
  assert.equal(beforeIn - await balance(input), amount);
  assert.ok(received >= minimum);
  assert.equal(received, quoted);
  assert.equal(await allowance(), 0n);
  if (!v3) assert.equal((await permitAllowance())[0], 0n);
  return { approvals, hash, spentRaw: String(amount), minimumRaw: String(minimum), receivedRaw: String(received) };
}

// Fork reads can arrive in parallel. Keep public archive requests serial and read-only.
async function archiveProxy() {
  const upstream = process.env.FORK_RPC_URL || sample.rpc;
  const reads = new Set(['eth_chainId', 'net_version', 'eth_blockNumber', 'eth_getBlockByNumber',
    'eth_getBlockByHash', 'eth_getBalance', 'eth_getTransactionCount', 'eth_getCode', 'eth_getStorageAt',
    'eth_getProof', 'eth_getTransactionByHash', 'eth_getTransactionReceipt', 'eth_getLogs', 'eth_gasPrice']);
  let tail = Promise.resolve();
  const server = createServer(async (req, res) => {
    let id = null;
    try {
      let body = '';
      for await (const chunk of req) body += chunk;
      const request = JSON.parse(body);
      id = request.id;
      assert.ok(reads.has(request.method), `Unsupported fork read: ${request.method}`);
      const result = tail.then(async () => {
        await delay(750);
        for (let attempt = 0; ; attempt++) {
          const reply = await fetch(upstream, { method: 'POST', headers: { 'content-type': 'application/json' },
            body, signal: AbortSignal.timeout(15000) });
          const text = await reply.text();
          if ((reply.status === 429 || text.includes('rate limit exceeded')) && attempt < 4) {
            await delay(1000 * 2 ** attempt);
            continue;
          }
          if (!reply.ok) throw Error(`Archive HTTP ${reply.status}`);
          return text;
        }
      });
      tail = result.catch(() => {});
      res.end(await result);
    } catch (e) {
      res.end(JSON.stringify({ jsonrpc: '2.0', id, error: { code: -32000, message: e.message } }));
    }
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  return server;
}

async function main() {
  if (process.argv.includes('--archive-proxy')) {
    const proxy = await archiveProxy();
    console.log(`http://127.0.0.1:${proxy.address().port}`);
    return;
  }
  const dir = fs.mkdtempSync('/tmp/wallet-fork-');
  const socket = `${dir}/rpc`;
  const proxy = await archiveProxy();
  const child = spawn(process.env.ANVIL_BIN || 'anvil', ['--host', '127.0.0.1', '--port', '0', '--ipc', socket,
    '--silent', '--fork-url', `http://127.0.0.1:${proxy.address().port}`,
    '--fork-block-number', String(sample.blockNumber), '--chain-id', '31337'], { stdio: ['ignore', 'ignore', 'inherit'] });
  let failure;
  child.on('error', e => { failure = e; });
  const stop = () => child.kill();
  process.once('exit', stop);
  let provider;
  try {
    for (let i = 0; !fs.existsSync(socket); i++) {
      if (failure || child.exitCode !== null || i >= 600) throw failure || Error('Anvil IPC startup failed');
      await delay(100);
    }
    provider = new IpcSocketProvider(socket);
    const rpc = (method, params) => provider.send(method, params);
    assert.match(await rpc('web3_clientVersion', []), /anvil/i);
    assert.equal(BigInt(await rpc('eth_chainId', [])), 31337n);
    assert.equal((await rpc('eth_getBlockByNumber', ['latest', false])).hash, sample.blockHash);
    const [wallet] = await rpc('eth_accounts', []);
    for (const row of sample.rows) {
      const snapshot = await rpc('evm_snapshot', []);
      console.log(row.protocol, row.direction, await exercise(rpc, row, wallet));
      assert.equal(await rpc('evm_revert', [snapshot]), true);
    }
  } finally {
    provider?.destroy();
    stop();
    proxy.close();
    fs.rmSync(dir, { recursive: true, force: true });
  }
}
module.exports = {archiveProxy};
if (require.main === module) main().catch(e => { console.error(e.info?.error || e); process.exitCode = 1; });
