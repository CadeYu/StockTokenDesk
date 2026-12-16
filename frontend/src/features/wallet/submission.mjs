const address = /^0x[\da-f]{40}$/i;
const hashValue = /^0x[\da-f]{64}$/i;
const quantity = /^0x(?:0|[1-9a-f][\da-f]*)$/i;
const transfer = '0xddf252ad1be2c89b69c2b068fc378daa952ba7f163c4a11628f55a4df523b3ef';
const emptyEvidence = {blockHash: null, height: null, gasUsed: null, gasCostWei: null, receivedRaw: null};
const same = (a, b) => typeof a === 'string' && typeof b === 'string' && a.toLowerCase() === b.toLowerCase();

function requireValue(ok, message) {
  if (!ok) throw new Error(message);
}

function hexChain(id) {
  requireValue((typeof id === 'number' && Number.isSafeInteger(id) && id > 0) ||
    (typeof id === 'string' && (quantity.test(id) || /^[1-9]\d*$/.test(id))), 'Invalid chain ID.');
  return '0x' + BigInt(id).toString(16);
}

function withTimeout(promise, ms) {
  let timer;
  const timeout = new Promise((_, reject) => {
    timer = setTimeout(() => reject(new Error('Wallet request timed out.')), ms);
  });
  return Promise.race([promise, timeout]).finally(() => clearTimeout(timer));
}

function receivedAmount(intent, receipt) {
  if (!intent.outputToken || !Array.isArray(receipt.logs)) return null;
  const owner = '0x' + intent.transaction.from.slice(2).padStart(64, '0');
  let received = null;
  for (const log of receipt.logs) {
    if (!same(log?.address, intent.outputToken) || !same(log.topics?.[0], transfer)) continue;
    if (log.removed || !same(log.blockHash, receipt.blockHash) || !same(log.transactionHash, receipt.transactionHash) ||
        log.topics.length !== 3 || !log.topics.slice(1).every(topic => /^0x0{24}[\da-f]{40}$/i.test(topic)) ||
        !hashValue.test(log.data) || same(log.topics[1], owner)) return null;
    if (same(log.topics[2], owner)) {
      // Multiple credits cannot be attributed to one swap output without route-specific evidence.
      if (received !== null) return null;
      received = BigInt(log.data).toString();
    }
  }
  return received;
}

export function createSubmissionJournal({chainId, account, provider, storage = globalThis.sessionStorage, timeoutMs = 30_000}) {
  const chain = hexChain(chainId);
  requireValue(address.test(account) && Number.isSafeInteger(timeoutMs) && timeoutMs > 0, 'Invalid journal scope or timeout.');
  const owner = account.toLowerCase();
  const key = `stocktokendesk:submission:v1:${chain}:${owner}`;
  const read = () => JSON.parse(storage.getItem(key));
  const rpc = (method, params = []) => withTimeout(provider.request({method, params}), timeoutMs);
  async function checkChain() {
    requireValue(hexChain(await rpc('eth_chainId')) === chain, 'Wallet chain changed.');
  }
  function save(previous, next) {
    requireValue(JSON.stringify(read()) === JSON.stringify(previous), 'Journal changed. Read the current submission.');
    storage.setItem(key, JSON.stringify(next));
    return next;
  }

  async function submit({kind, transaction, outputToken = null, pool = null, beforeSend}) {
    const previous = read();
    requireValue(!previous || ['rejected', 'success', 'failed'].includes(previous.status), 'Resolve the current submission first.');
    requireValue(kind === 'swap' || kind === 'approval', 'Invalid submission kind.');
    requireValue(outputToken === null || (kind === 'swap' && address.test(outputToken)), 'Invalid output token.');
    const tx = {...transaction};
    requireValue(same(tx.from, owner) && hexChain(tx.chainId) === chain && address.test(tx.to) &&
      /^0x(?:[\da-f]{2})*$/i.test(tx.data) && quantity.test(tx.value), 'Invalid scoped transaction.');
    await checkChain();
    // Pin the nonce so a previous identical approval cannot satisfy manual recovery.
    tx.nonce ??= await rpc('eth_getTransactionCount', [owner, 'pending']);
    requireValue(quantity.test(tx.nonce), 'Invalid transaction nonce.');
    if (beforeSend !== undefined) await beforeSend();
    const record = save(previous, {id: globalThis.crypto.randomUUID(), status: 'uncertain', hash: null,
      intent: {kind, transaction: tx, outputToken, pool}, ...emptyEvidence});
    function settle(hash, status) {
      const current = read();
      if (current?.id !== record.id || current.status !== 'uncertain') return current;
      return save(current, {...record, hash, status});
    }
    // Keep listening after a timeout: wallets can still return a hash or a rejection later.
    const submission = Promise.resolve().then(() => provider.request({method: 'eth_sendTransaction', params: [tx]})).then(
      hash => hashValue.test(hash) ? settle(hash.toLowerCase(), 'pending') : read(),
      error => error?.code === 4001 ? settle(null, 'rejected') : read());
    let timer;
    try {
      return await Promise.race([submission, new Promise(resolve => { timer = setTimeout(() => resolve(record), timeoutMs); })]);
    } finally { clearTimeout(timer); }
  }

  async function recover(suppliedHash) {
    const record = read();
    requireValue(record && record.status !== 'rejected', 'No recoverable submission.');
    const hash = suppliedHash ?? record.hash;
    requireValue(hashValue.test(hash) && (!record.hash || same(record.hash, hash)), 'Supply the matching transaction hash.');
    await checkChain();
    const tx = record.intent.transaction;
    const mined = await rpc('eth_getTransactionByHash', [hash]);
    if (mined === null) requireValue(record.hash, 'Unknown transaction.');
    else requireValue(same(mined.hash, hash) && same(mined.from, owner) && same(mined.to, tx.to) &&
      same(mined.input, tx.data) && same(mined.value, tx.value) && same(mined.nonce, tx.nonce) &&
      (mined.chainId == null || hexChain(mined.chainId) === chain), 'Transaction does not match the submission intent.');
    const next = {...record, ...emptyEvidence, hash: hash.toLowerCase(), status: 'pending'};
    const receipt = mined && await rpc('eth_getTransactionReceipt', [hash]);
    if (receipt != null) {
      requireValue(same(receipt.transactionHash, hash) && same(receipt.from, owner) && same(receipt.to, tx.to) &&
        quantity.test(receipt.blockNumber) && hashValue.test(receipt.blockHash), 'Receipt identity mismatch.');
      const block = await rpc('eth_getBlockByNumber', [receipt.blockNumber, false]);
      if (block && same(block.hash, receipt.blockHash) && same(mined.blockHash, receipt.blockHash) &&
          same(mined.blockNumber, receipt.blockNumber)) {
        requireValue(same(block.number, receipt.blockNumber) && block.transactions.some(entry => same(entry, hash)), 'Canonical block identity mismatch.');
        requireValue(receipt.status === '0x1' || receipt.status === '0x0', 'Unknown receipt status.');
        next.status = receipt.status === '0x1' ? 'success' : 'failed';
        next.blockHash = block.hash;
        next.height = BigInt(receipt.blockNumber).toString();
        if (quantity.test(receipt.gasUsed)) {
          const used = BigInt(receipt.gasUsed);
          next.gasUsed = used.toString();
          if (quantity.test(receipt.effectiveGasPrice)) next.gasCostWei = (used * BigInt(receipt.effectiveGasPrice)).toString();
        }
        if (next.status === 'success') next.receivedRaw = receivedAmount(record.intent, receipt);
      }
    }
    await checkChain();
    return save(record, next);
  }
  return {read, submit, recover};
}
