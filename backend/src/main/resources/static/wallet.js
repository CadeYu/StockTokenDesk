window.WalletPanel = (() => {
  // Chain 4663, docs/project/snapshots/2026-12-07-pool-evidence/official-deployments.json.
  const chain = '0x1237';
  const router = '0xCaf681a66D020601342297493863E78C959E5cb2';
  const permit = '0x000000000022D473030F116dDEE9F6B43aC78BA3';
  const universal = '0x204FAca1764B154221e35c0d20aBb3c525710498';
  const address = /^0x[0-9a-f]{40}$/i;
  const hash = /^0x[0-9a-f]{64}$/i;
  const same = (a, b) => typeof a === 'string' && typeof b === 'string' && a.toLowerCase() === b.toLowerCase();
  let dispose;

  function decode(data, count) {
    if (typeof data !== 'string' || data.length !== 2 + 64 * count || !/^0x[0-9a-f]+$/i.test(data)) {
      throw new Error('Invalid allowance response.');
    }
    return data.slice(2).match(/.{64}/g).map(word => BigInt('0x' + word));
  }

  async function allowances(rpc, quote, owner) {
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

  async function receipt(rpc, id, owner) {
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

  function reset() { dispose?.(); dispose = undefined; }

  function show(root, quote) {
    reset();
    const panel = document.createElement('section');
    panel.setAttribute('data-wallet-panel', '');
    panel.innerHTML = `<h4>Wallet diagnostics</h4>
      <p>Signing disabled while execution eligibility and quote expiry are unresolved.</p>
      <button type="button" data-wallet-connect>Connect wallet</button>
      <button type="button" data-wallet-switch hidden>Switch to chain 4663</button>
      <p role="status" data-wallet-status></p>
      <h5>Input token allowance</h5><p role="status" data-wallet-allowance></p>
      <button type="button" data-wallet-refresh disabled>Refresh allowance</button>
      <h5>Look up a wallet transaction</h5>
      <label>Transaction hash<input data-wallet-hash spellcheck="false" autocomplete="off" placeholder="0x..."></label>
      <button type="button" data-wallet-lookup disabled>Check receipt</button>
      <p role="status" data-wallet-receipt></p><p data-wallet-index>Index status unknown.</p>`;
    root.append(panel);
    const el = key => panel.querySelector(`[data-wallet-${key}]`);
    const provider = window.ethereum;
    let version = 0, lookupVersion = 0, account;
    const listeners = [];
    dispose = () => {
      version++;
      for (const [name, fn] of listeners) provider.removeListener?.(name, fn);
      panel.remove();
    };
    function clear() {
      account = null;
      el('receipt').textContent = '';
      el('allowance').textContent = 'Allowance unknown.';
      el('lookup').disabled = el('refresh').disabled = true;
      el('switch').hidden = true;
      return ++version;
    }
    clear();
    if (quote?.chainId !== 4663 || !provider?.request) {
      el('status').textContent = quote?.chainId !== 4663 ? 'Unsupported review chain.' : 'No injected wallet found.';
      el('connect').disabled = true;
      return;
    }
    async function rpc(method, params = []) {
      let timer;
      try {
        return await Promise.race([provider.request({method, params}), new Promise((_, reject) => {
          timer = setTimeout(() => reject(new Error('Wallet timed out.')), 30000);
        })]);
      } finally { clearTimeout(timer); }
    }
    async function sync(action) {
      const run = clear();
      el('connect').disabled = true;
      el('status').textContent = 'Checking wallet...';
      try {
        if (action === 'connect') await rpc('eth_requestAccounts');
        if (action === 'switch') await rpc('wallet_switchEthereumChain', [{chainId: chain}]);
        if (run !== version) return;
        const [accounts, network] = await Promise.all([rpc('eth_accounts'), rpc('eth_chainId')]);
        if (run !== version) return;
        if (!Array.isArray(accounts) || !address.test(accounts[0])) { el('status').textContent = 'Connect a wallet to inspect this review.'; return; }
        if (!same(network, chain)) { el('status').textContent = 'Wrong chain. Select chain 4663.'; el('switch').hidden = false; return; }
        account = accounts[0];
        el('status').textContent = `Account ${account} | Chain 4663`;
        el('lookup').disabled = false;
        el('allowance').textContent = 'Reading allowance...';
        try {
          const message = await allowances(rpc, quote, account);
          if (run === version) el('allowance').textContent = message;
        } catch { if (run === version) el('allowance').textContent = 'Allowance unavailable. Retry the read.'; }
        if (run === version) el('refresh').disabled = false;
      } catch (error) {
        if (run === version) {
          el('status').textContent = error?.code === 4001 ? 'Wallet request rejected.' : 'Wallet unavailable. Reconnect to retry.';
          el('switch').hidden = action !== 'switch';
        }
      } finally { if (run === version) el('connect').disabled = !!account; }
    }
    el('connect').onclick = () => sync('connect');
    el('switch').onclick = () => sync('switch');
    el('refresh').onclick = () => sync();
    el('hash').oninput = () => { lookupVersion++; el('receipt').textContent = ''; };
    el('lookup').onclick = async () => {
      const id = el('hash').value.trim();
      const run = version, lookup = ++lookupVersion;
      if (!hash.test(id)) { el('receipt').textContent = 'Enter a 32-byte transaction hash.'; return; }
      el('receipt').textContent = 'Looking up receipt...';
      let message;
      try { message = await receipt(rpc, id, account); } catch { message = 'Receipt lookup unavailable. Retry the lookup.'; }
      if (run === version && lookup === lookupVersion) el('receipt').textContent = message;
    };
    for (const name of ['accountsChanged', 'chainChanged', 'connect', 'disconnect']) {
      const fn = name === 'disconnect' ? () => {
        clear(); el('status').textContent = 'Wallet disconnected.'; el('connect').disabled = false;
      } : () => sync();
      if (provider.on) { provider.on(name, fn); listeners.push([name, fn]); }
    }
    sync();
  }
  return {show, reset};
})();
