import {AbiCoder, Interface, ZeroAddress, formatUnits, keccak256} from './vendor/ethers-6.17.0.js';

import {createSubmissionJournal} from './wallet-submission.js';
import {receiptText} from './wallet-recovery.js';

const forkId = 31337;
const mainnetId = 4663;
const swapRouter = '0xcaf681a66d020601342297493863e78c959e5cb2';
const permit2 = '0x000000000022d473030f116ddee9f6b43ac78ba3';
const universalRouter = '0x204faca1764b154221e35c0d20abb3c525710498';
const abi = AbiCoder.defaultAbiCoder();
const keyType = '(address,address,uint24,int24,address)';
const same = (a, b) => typeof a === 'string' && typeof b === 'string' && a.toLowerCase() === b.toLowerCase();
function check(ok, message) { if (!ok) throw Error(message); }
function encode(signature, args) {
  const iface = new Interface(['function ' + signature]);
  return iface.encodeFunctionData(iface.fragments[0], args);
}

export function checkedSwap(plan, selection, owner, signingChainId) {
  const chain = '0x' + signingChainId.toString(16);
  const q = plan.quote, input = selection.tokenIn.address, output = selection.tokenOut.address;
  const v3 = selection.kind === 'V3_EXACT_INPUT_PREVIEW';
  const router = v3 ? swapRouter : universalRouter;
  check([forkId, mainnetId].includes(signingChainId) && plan.signingChainId === signingChainId && same(plan.account, owner) && same(plan.recipient, owner) &&
    same(plan.spender, v3 ? router : permit2), 'Account, chain or spender mismatch.');
  const amount = selection.amountInRaw, minimum = q.minimumOutRaw;
  let data;
  if (v3) {
    const swap = encode('exactInputSingle((address,address,uint24,address,uint256,uint256,uint160))',
      [[input, output, selection.feePips, owner, amount, minimum, 0]]);
    data = encode('multicall(uint256,bytes[])', [plan.deadline, [swap]]);
  } else {
    const k = selection.poolKey;
    check(same(k.hooks, ZeroAddress) && Number.isInteger(k.tickSpacing) && k.tickSpacing > 0 && k.tickSpacing <= 32767 && same(q.poolKey.hooks, k.hooks) &&
      q.poolKey.tickSpacing === k.tickSpacing, 'Unsupported pool key.');
    const key = [k.currency0, k.currency1, k.feePips, k.tickSpacing, k.hooks];
    check(same(keccak256(abi.encode([keyType], [key])), selection.poolId), 'Pool key does not match selected PoolId.');
    const swap = abi.encode([`(${keyType},bool,uint128,uint128,uint256,bytes)`],
      [[key, same(k.currency0, input), amount, minimum, 0, '0x']]);
    const settle = abi.encode(['address', 'uint256'], [input, amount]);
    const take = abi.encode(['address', 'uint256'], [output, minimum]);
    const actions = abi.encode(['bytes', 'bytes[]'], ['0x060c0f', [swap, settle, take]]);
    data = encode('execute(bytes,bytes[],uint256)', ['0x10', [actions], plan.deadline]);
  }
  const tx = plan.transaction;
  check(same(tx.from, owner) && same(tx.to, router) && tx.chainId === chain && tx.value === '0x0' && same(tx.data, data),
    'Unsigned transaction differs from the reviewed route.');
  return {from: owner, to: router, value: '0x0', chainId: chain, data};
}

export function checkFreshness(plan, anchor, head, elapsedMillis) {
    check(same(anchor?.hash, plan.quote.blockHash) && BigInt(head.number) >= plan.quote.blockNumber &&
      BigInt(head.number) - BigInt(plan.quote.blockNumber) <= plan.maxBlockLag &&
      BigInt(anchor.timestamp) + BigInt(plan.ttlSeconds) === BigInt(plan.deadline) &&
      BigInt(head.timestamp) < plan.deadline && elapsedMillis < plan.ttlSeconds * 1000, 'Quote expired or its block changed. Request a new plan.');
}

export function show(root, selection, validate, signal, localFork) {
  const signingChainId = localFork ? forkId : mainnetId;
  const chain = '0x' + signingChainId.toString(16);
  const endpoint = localFork ? '/api/local-fork/execution-plans' : '/api/mainnet/execution-plans';
  root.innerHTML = `<h4>${localFork ? 'Local fork' : 'Mainnet'} execution / ${signingChainId}</h4><pre data-terms></pre><p role="status"></p><label hidden>Wallet transaction hash <input spellcheck="false"></label><button type="button">Connect and request plan</button>`;
  const terms = root.querySelector('pre'), status = root.querySelector('p'), button = root.querySelector('button');
  const recovery = root.querySelector('label'), hashInput = recovery.querySelector('input');
  const provider = window.ethereum;
  const rpc = (method, params = []) => provider.request({method, params});
  const v3 = selection.kind === 'V3_EXACT_INPUT_PREVIEW';
  const token = selection.tokenIn.address, amount = BigInt(selection.amountInRaw);
  let generation = 0, plan, owner, journal, action = 'quote', started;
  function next(name, label) { action = name; button.textContent = label; }
  function reset() {
    recheck.hidden = true; generation++; plan = null; journal = null; recovery.hidden = true; hashInput.value = ''; terms.textContent = ''; button.disabled = false;
    next('quote', 'Connect and request plan'); status.textContent = 'Request a fresh account-bound plan.';
  }
  const events = ['accountsChanged', 'chainChanged', 'disconnect'];
  const cleanup = () => { generation++; events.forEach(name => provider?.removeListener?.(name, reset)); };
  events.forEach(name => provider?.on?.(name, reset));
  signal.addEventListener('abort', cleanup, {once: true});
  // Closing or replacing a review can happen without changing the quote form.
  const observer = new MutationObserver(() => { if (!root.isConnected) { cleanup(); observer.disconnect(); } });
  observer.observe(root.getRootNode(), {childList: true, subtree: true});
  async function verify(g) {
    const [network, accounts] = await Promise.all([rpc('eth_chainId'), rpc('eth_accounts')]);
    check(g === generation && root.isConnected && !signal.aborted && network === chain && same(accounts[0], owner), `Select the reviewed account on chain ${signingChainId}.`);
  }
  async function fresh(g) {
    const q = plan.quote;
    const [anchor, head] = await Promise.all([rpc('eth_getBlockByNumber', ['0x' + q.blockNumber.toString(16), false]),
      rpc('eth_getBlockByNumber', ['latest', false])]);
    await verify(g);
    checkFreshness(plan, anchor, head, performance.now() - started);
  }
  async function requiredApproval() {
    const call = (target, sig, args) => rpc('eth_call', [{to: target, data: encode(sig, args)}, 'latest']);
    const [limit] = abi.decode(['uint256'], await call(token, 'allowance(address,address)', [owner, plan.spender]));
    if (limit < amount) return {to: token, data: encode('approve(address,uint256)', [plan.spender, amount]), label: 'Approve input token'};
    if (!v3) {
      const [limit, expiry] = abi.decode(['uint160','uint48','uint48'], await call(permit2, 'allowance(address,address,address)', [owner, token, universalRouter]));
      const head = await rpc('eth_getBlockByNumber', ['latest', false]);
      if (limit < amount || expiry <= BigInt(head.timestamp)) return {to: permit2, data: encode('approve(address,address,uint160,uint48)',
        [token, universalRouter, amount, plan.deadline]), label: 'Approve Permit2 spending'};
    }
    return null;
  }
  async function review(g) {
    plan = null; terms.textContent = ''; started = performance.now();
    const response = await fetch(endpoint, {method: 'POST', signal, headers: {'Content-Type': 'application/json'},
      body: JSON.stringify({account: owner, protocol: v3 ? 'v3' : 'v4', pool: selection.pool ?? selection.poolId,
        direction: selection.direction, amountInRaw: selection.amountInRaw, slippageBps: selection.slippageBps})});
    const candidate = await response.json();
    check(response.ok, candidate.detail || 'Account-bound quote unavailable.');
    await verify(g); validate(candidate.quote);
    check(Number.isSafeInteger(candidate.deadline) && Number.isSafeInteger(candidate.ttlSeconds) && candidate.ttlSeconds > 0 &&
      Number.isSafeInteger(candidate.maxBlockLag) && candidate.maxBlockLag >= 0, 'Invalid quote policy.');
    if (!localFork) check(typeof candidate.planId === 'string' && /^[0-9a-f-]{36}$/i.test(candidate.planId), 'Missing mainnet plan identity.');
    checkedSwap(candidate, selection, owner, signingChainId); plan = candidate;
    await fresh(g);
    const approval = await requiredApproval();
    const price = await preflight(approval ? approvalCall(approval) : checkedSwap(plan, selection, owner, signingChainId));
    await verify(g);
    terms.textContent = [`Account / recipient ${owner}`, `Pool ${selection.pool ?? selection.poolId}`,
      `Pay ${formatUnits(amount, selection.tokenIn.decimals)} ${selection.tokenIn.symbol}`, `Expected ${formatUnits(plan.quote.expectedOutRaw, selection.tokenOut.decimals)} / minimum ${formatUnits(plan.quote.minimumOutRaw, selection.tokenOut.decimals)} ${selection.tokenOut.symbol}`,
      `Authorize ${approval?.to === permit2 ? universalRouter : plan.spender} | Max ${amount} raw`, `Estimated gas for this step: ${price.gas} units at ${price.rate} wei per gas`, `Block ${plan.quote.blockNumber} | Deadline ${plan.deadline} (chain time)`].join('\n');
    next(approval ? 'approve' : 'swap', approval?.label || 'Confirm reviewed swap');
    status.textContent = approval ? 'Authorization required for this input.' : 'Review the new terms before confirming.';
  }
  function approvalCall(approval) {
    return {from: owner, chainId: chain, value: '0x0', to: approval.to, data: approval.data};
  }
  async function preflight(transaction) {
    const tx = {from: transaction.from, to: transaction.to, value: transaction.value, data: transaction.data};
    const [raw, native, estimate, rate] = await Promise.all([
      rpc('eth_call', [{to: token, data: encode('balanceOf(address)', [owner])}, 'latest']),
      rpc('eth_getBalance', [owner, 'latest']), rpc('eth_estimateGas', [tx]), rpc('eth_gasPrice')]);
    check(abi.decode(['uint256'], raw)[0] >= amount, 'Insufficient input token balance.');
    const gas = BigInt(estimate), gasPrice = BigInt(rate);
    check(gas > 0n && BigInt(native) >= gas * gasPrice, 'Insufficient native balance for estimated gas.');
    return {gas, rate: gasPrice};
  }
  async function beforeSend(g) {
    if (!localFork) {
      const response = await fetch(`${endpoint}/${plan.planId}/recheck`, {method: 'POST', signal, cache: 'no-store',
        headers: {'Content-Type': 'application/json'}, body: JSON.stringify({chainId: signingChainId, account: owner})});
      check(response.status === 204, 'Signing checks did not pass. Request a new plan.');
    }
    await fresh(g);
    check(localFork || Date.now() < plan.deadline * 1000, 'Quote expired. Request a new plan.');
  }
  function track(record) {
    plan = null; terms.textContent = ''; recovery.hidden = !!record.hash;
    next('receipt', 'Check receipt');
    status.textContent = record.hash ? `Pending confirmation: ${record.hash}` : 'Submission outcome unknown. Check wallet activity and enter the transaction hash.';
  }
  async function receipt(g) {
    await verify(g);
    let record = journal.read();
    if (record.status === 'rejected') { reset(); status.textContent = 'Wallet request rejected.'; return; }
    if (!record.hash && !hashInput.value.trim()) { track(record); return; }
    record = await journal.recover(record.hash ?? hashInput.value.trim());
    await verify(g); recovery.hidden = true;
    if (record.status === 'pending' || record.status === 'uncertain') { track(record); return; }
    if (record.status === 'success' && record.intent.kind === 'approval') { await review(g); return; }
    const message = await receiptText(record);
    await verify(g); status.textContent = message;
    next('quote', 'Request fresh plan');
    recheck.hidden = false;
  }
  const recheck = document.createElement('button');
  recheck.type = 'button'; recheck.textContent = 'Recheck last receipt'; recheck.hidden = true; root.append(recheck);
  recheck.onclick = () => { recheck.hidden = true; next('receipt', 'Check receipt'); button.click(); };
  button.onclick = async () => {
    const g = generation; button.disabled = true; recheck.hidden = true;
    try {
      if (action === 'quote') {
        [owner] = await rpc('eth_requestAccounts');
        if (await rpc('eth_chainId') !== chain) { next('switch', `Switch to chain ${signingChainId}`); return; }
        await verify(g);
        const reconnect = !journal;
        journal = createSubmissionJournal({chainId: signingChainId, account: owner, provider});
        const previous = journal.read();
        if (previous && (['uncertain', 'pending'].includes(previous.status) || reconnect && previous.status !== 'rejected')) {
          track(previous); await receipt(g);
        } else await review(g);
      } else if (action === 'switch') {
        await rpc('wallet_switchEthereumChain', [{chainId: chain}]); reset();
      } else if (action === 'receipt') await receipt(g);
      else {
        await fresh(g);
        const approval = await requiredApproval();
        await verify(g);
        check((action === 'approve') === !!approval && (!approval || approval.label === button.textContent), 'Allowance changed. Request a fresh plan.');
        const transaction = approval ? approvalCall(approval) : checkedSwap(plan, selection, owner, signingChainId);
        await preflight(transaction);
        await rpc('eth_call', [{from: owner, to: transaction.to, data: transaction.data, value: '0x0'}, 'latest']);
        await verify(g);
        const record = await journal.submit({kind: approval ? 'approval' : 'swap', transaction,
          outputToken: approval ? null : selection.tokenOut.address, pool: approval ? null : selection.pool ?? selection.poolId, beforeSend: () => beforeSend(g)});
        if (g !== generation) return;
        track(record); await receipt(g);
      }
    } catch (error) {
      if (g === generation) {
        if (action !== 'receipt') { plan = null; terms.textContent = ''; next('quote', 'Request fresh plan'); }
        status.textContent = error.code === 4001 ? 'Wallet request rejected.' : error.message;
      }
    } finally { if (g === generation) button.disabled = false; }
  };
  if (!provider) { button.disabled = true; status.textContent = `Connect a wallet on chain ${signingChainId}.`; }
}
