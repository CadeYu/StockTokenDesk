import * as RequestFailure from './request-failure.mjs';
import {AbiCoder, Interface, ZeroAddress, formatUnits, keccak256} from 'ethers';

import {createSubmissionJournal} from './submission.mjs';
import {receiptText} from './recovery.mjs';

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
  check(v3 || selection.kind === 'V4_EXACT_INPUT_PREVIEW', 'Unsupported swap protocol.');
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
  const quantity = /^0x(?:0|[1-9a-f][0-9a-f]*)$/i;
  check(same(anchor?.hash, plan.quote.blockHash) && quantity.test(anchor.number) &&
    BigInt(anchor.number) === BigInt(plan.quote.blockNumber) && quantity.test(head?.number) &&
    quantity.test(anchor.timestamp) && quantity.test(head.timestamp) &&
    BigInt(head.number) >= BigInt(anchor.number) && BigInt(head.number) - BigInt(anchor.number) <= plan.maxBlockLag &&
    BigInt(head.timestamp) >= BigInt(anchor.timestamp) && BigInt(anchor.timestamp) + BigInt(plan.ttlSeconds) === BigInt(plan.deadline) &&
    BigInt(head.timestamp) < plan.deadline && elapsedMillis >= 0 && elapsedMillis < plan.ttlSeconds * 1000,
    'Quote expired or its block changed. Request a new plan.');
}

export const initialExecution = {action: 'quote', label: 'Connect and request plan', terms: '', status: '', manualHash: false, canRecheck: false, busy: false};

export function executionSession({selection, validate, signal, localFork, provider, render}) {
  const signingChainId = localFork ? forkId : mainnetId;
  const chain = '0x' + signingChainId.toString(16);
  const endpoint = localFork ? '/api/local-fork/execution-plans' : '/api/mainnet/execution-plans';
  let view = {...initialExecution};
  function update(patch) {
    if (signal.aborted) return;
    view = {...view, ...patch};
    render(view);
  }
  const rpc = (method, params = []) => provider.request({method, params});
  const v3 = selection.kind === 'V3_EXACT_INPUT_PREVIEW';
  const token = selection.tokenIn.address, amount = BigInt(selection.amountInRaw);
  let generation = 0, plan, owner, journal, started;
  function next(action, label) { update({action, label}); }
  function reset() {
    generation++; plan = null; journal = null;
    update({...initialExecution, status: 'Request a fresh account-bound plan.'});
  }
  const events = ['accountsChanged', 'chainChanged', 'disconnect'];
  events.forEach(name => provider?.on?.(name, reset));
  signal.addEventListener('abort', () => {
    generation++;
    events.forEach(name => provider?.removeListener?.(name, reset));
  }, {once: true});
  async function verify(g) {
    const [network, accounts] = await Promise.all([rpc('eth_chainId'), rpc('eth_accounts')]);
    check(g === generation && !signal.aborted && network === chain && same(accounts[0], owner), `Select the reviewed account on chain ${signingChainId}.`);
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
    plan = null; update({terms: ''}); started = performance.now();
    const response = await fetch(endpoint, {method: 'POST', signal, headers: {'Content-Type': 'application/json'},
      body: JSON.stringify({account: owner, protocol: v3 ? 'v3' : 'v4', pool: selection.pool ?? selection.poolId,
        direction: selection.direction, amountInRaw: selection.amountInRaw, slippageBps: selection.slippageBps})});
    await RequestFailure.check(response);
    const candidate = await response.json();
    await verify(g); check(validate(candidate.quote) === true, 'Quote does not match this review.');
    check(Number.isSafeInteger(candidate.deadline) && Number.isSafeInteger(candidate.ttlSeconds) && candidate.ttlSeconds > 0 &&
      Number.isSafeInteger(candidate.maxBlockLag) && candidate.maxBlockLag >= 0, 'Invalid quote policy.');
    if (!localFork) check(typeof candidate.planId === 'string' && /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i.test(candidate.planId), 'Missing mainnet plan identity.');
    checkedSwap(candidate, selection, owner, signingChainId); plan = candidate;
    await fresh(g);
    const approval = await requiredApproval();
    const price = await preflight(approval ? approvalCall(approval) : checkedSwap(plan, selection, owner, signingChainId));
    await verify(g);
    update({terms: [`Account / recipient ${owner}`, `Pool ${selection.pool ?? selection.poolId}`,
      `Pay ${formatUnits(amount, selection.tokenIn.decimals)} ${selection.tokenIn.symbol}`, `Expected ${formatUnits(plan.quote.expectedOutRaw, selection.tokenOut.decimals)} / minimum ${formatUnits(plan.quote.minimumOutRaw, selection.tokenOut.decimals)} ${selection.tokenOut.symbol}`,
      `Authorize ${approval?.to === permit2 ? universalRouter : plan.spender} | Max ${amount} raw`, `Estimated gas for this step: ${price.gas} units at ${price.rate} wei per gas`, `Block ${plan.quote.blockNumber} | Deadline ${plan.deadline} (chain time)`].join('\n')});
    next(approval ? 'approve' : 'swap', approval?.label || 'Confirm reviewed swap');
    update({status: approval ? 'Authorization required for this input.' : 'Review the new terms before confirming.'});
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
      await verify(g);
      const response = await fetch(`${endpoint}/${plan.planId}/recheck`, {method: 'POST', signal, cache: 'no-store',
        headers: {'Content-Type': 'application/json'}, body: JSON.stringify({chainId: signingChainId, account: owner})});
      await RequestFailure.check(response);
      check(response.status === 204, 'Signing checks did not pass. Request a new plan.');
    }
    await fresh(g);
    check(localFork || Date.now() < plan.deadline * 1000, 'Quote expired. Request a new plan.');
  }
  function track(record) {
    plan = null; update({terms: '', manualHash: !record.hash});
    next('receipt', 'Check receipt');
    update({status: record.hash ? `Pending confirmation: ${record.hash}` : 'Submission outcome unknown. Check wallet activity and enter the transaction hash.'});
  }
  async function receipt(g, manualHash = '') {
    await verify(g);
    let record = journal.read();
    if (record.status === 'rejected') { reset(); update({status: 'Wallet request rejected. Request a fresh plan when ready.'}); return; }
    if (!record.hash && !manualHash.trim()) { track(record); return; }
    record = await journal.recover(record.hash ?? manualHash.trim());
    await verify(g); update({manualHash: false});
    if (record.status === 'pending' || record.status === 'uncertain') { track(record); return; }
    if (record.status === 'success' && record.intent.kind === 'approval') { await review(g); return; }
    const message = await receiptText(record);
    await verify(g); update({status: message});
    next('quote', 'Request fresh plan');
    update({canRecheck: true});
  }
  async function perform(manualHash = '', recheck = false) {
    if (view.busy || signal.aborted || !provider) return;
    if (recheck) next('receipt', 'Check receipt');
    const {action, label} = view;
    const g = generation;
    update({busy: true, canRecheck: false});
    try {
      if (action === 'quote') {
        const [connected] = await rpc('eth_requestAccounts');
        if (g !== generation) return;
        owner = connected;
        const network = await rpc('eth_chainId');
        if (g !== generation) return;
        if (network !== chain) { next('switch', `Switch to chain ${signingChainId}`); return; }
        await verify(g);
        const reconnect = !journal;
        journal = createSubmissionJournal({chainId: signingChainId, account: owner, provider});
        const previous = journal.read();
        if (previous && (['uncertain', 'pending'].includes(previous.status) || reconnect && previous.status !== 'rejected')) {
          track(previous); await receipt(g);
        } else await review(g);
      } else if (action === 'switch') {
        await rpc('wallet_switchEthereumChain', [{chainId: chain}]); reset();
      } else if (action === 'receipt') await receipt(g, manualHash);
      else {
        await fresh(g);
        const approval = await requiredApproval();
        await verify(g);
        check((action === 'approve') === !!approval && (!approval || approval.label === label), 'Allowance changed. Request a fresh plan.');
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
        if (view.action !== 'receipt') { plan = null; update({terms: ''}); next('quote', 'Request fresh plan'); }
        const summary = error?.code === 4001 ? 'Wallet request rejected.' :
          error instanceof RequestFailure.Problem ? 'Execution check failed.' : error?.message || 'Wallet unavailable.';
        const guidance = view.action === 'receipt' ? 'Check wallet activity and retry the receipt lookup.' : 'Request a fresh plan and review its terms.';
        update({status: RequestFailure.describe(error, summary, guidance)});
      }
    } finally { if (g === generation) update({busy: false}); }
  }
  update(provider ? initialExecution : {...initialExecution, busy: true, status: `Connect a wallet on chain ${signingChainId}.`});
  return perform;
}
