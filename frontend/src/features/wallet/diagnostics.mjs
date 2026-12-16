// Chain 4663, docs/project/snapshots/2026-12-07-pool-evidence/official-deployments.json.
const chain = '0x1237';
const router = '0xCaf681a66D020601342297493863E78C959E5cb2';
const permit = '0x000000000022D473030F116dDEE9F6B43aC78BA3';
const universal = '0x204FAca1764B154221e35c0d20aBb3c525710498';
const address = /^0x[0-9a-f]{40}$/i;
const hash = /^0x[0-9a-f]{64}$/i;
const same = (a, b) => typeof a === 'string' && typeof b === 'string' && a.toLowerCase() === b.toLowerCase();


function decode(data, count) {
  if (typeof data !== 'string' || data.length !== 2 + 64 * count || !/^0x[0-9a-f]+$/i.test(data)) {
    throw new Error('Invalid allowance response.');
  }
  return data.slice(2).match(/.{64}/g).map(word => BigInt('0x' + word));
}

export async function allowances(rpc, quote, owner) {
  const v4 = quote.kind === 'V4_EXACT_INPUT_PREVIEW';
  if ((!v4 && quote.kind !== 'V3_EXACT_INPUT_PREVIEW') || !address.test(quote.tokenIn?.address) ||
      typeof quote.amountInRaw !== 'string' || !/^[1-9]\d{0,77}$/.test(quote.amountInRaw)) throw new Error('Invalid review terms.');
  const amount = BigInt(quote.amountInRaw);
  const block = await rpc('eth_getBlockByNumber', ['latest', false]);
  if (!/^0x[0-9a-f]+$/i.test(block?.number) || !/^0x[0-9a-f]+$/i.test(block.timestamp)) throw new Error('Invalid block response.');
  const token = quote.tokenIn.address;
  const call = (to, selector, args) => rpc('eth_call', [{to, data: selector + args.map(a => a.slice(2).padStart(64, '0')).join('')}, block.number]);
  const spender = v4 ? permit : router;
  const [erc, delegated] = await Promise.all([
    call(token, '0xdd62ed3e', [owner, spender]),
    v4 ? call(permit, '0x927da105', [owner, token, universal]) : null
  ]);
  const [approved] = decode(erc, 1);
  const lines = [`Block ${BigInt(block.number)} | Required ${amount} raw`,
    `${v4 ? 'Permit2' : 'SwapRouter02'} ${spender}: ${approved} raw (${approved >= amount ? 'sufficient' : 'insufficient'})`];
  if (v4) {
    const [limit, expiry, nonce] = decode(delegated, 3);
    if (limit >= 2n ** 160n || expiry >= 2n ** 48n || nonce >= 2n ** 48n) throw new Error('Invalid Permit2 response.');
    const state = BigInt(block.timestamp) > expiry ? 'expired' : limit >= amount ? 'sufficient' : 'insufficient';
    lines.push(`Universal Router ${universal}: ${limit} raw (${state}), expiry ${expiry} Unix seconds`);
  }
  return lines.join('\n');
}

export async function receipt(rpc, id, owner) {
  const tx = await rpc('eth_getTransactionByHash', [id]);
  if (tx === null) return 'Transaction not found on this chain.';
  if (!same(tx?.hash, id) || !same(tx.from, owner) || !same(tx.chainId, chain)) return 'Transaction hash, sender or chain mismatch.';
  const result = await rpc('eth_getTransactionReceipt', [id]);
  if (result === null) return tx.blockNumber === null ? 'Pending confirmation.' : 'Mined transaction; receipt unavailable.';
  if (!same(result.transactionHash, id) || !same(result.from, owner) || (result.chainId != null && !same(result.chainId, chain))) return 'Receipt identity mismatch.';
  if (!hash.test(result.blockHash) || !same(result.blockHash, tx.blockHash) || !same(result.blockNumber, tx.blockNumber)) return 'Receipt and transaction blocks differ. Refresh the lookup.';
  const canonical = await rpc('eth_getBlockByNumber', [result.blockNumber, false]);
  if (!same(canonical?.hash, result.blockHash)) return 'Receipt block changed. Refresh the lookup.';
  if (result.status === '0x1') return 'Receipt success.';
  if (result.status === '0x0') return 'Receipt failed.';
  return 'Receipt status unknown.';
}

