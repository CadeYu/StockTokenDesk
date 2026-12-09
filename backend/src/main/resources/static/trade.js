window.TradePanel = (() => {
  'use strict';
  const panel = () => document.getElementById('trade-panel');
  const address = /^0x[\da-f]{40}$/i;
  const hash = /^0x[\da-f]{64}$/i;
  const same = (a, b) => typeof a === 'string' && typeof b === 'string' && a.toLowerCase() === b.toLowerCase();
  let session;
  let quotes;

  function reset() {
    WalletPanel.reset();
    LpAnalysis.reset();
    session?.abort();
    quotes?.abort();
    panel()?.replaceChildren();
  }

  function requireMatch(condition) {
    if (!condition) throw new Error('Response does not match this request. Refresh to retry.');
  }

  async function read(url, signal) {
    const response = await fetch(url, { signal, cache: 'no-store', headers: { Accept: 'application/json' } });
    const body = await response.json().catch(() => null);
    if (!response.ok) {
      const reason = body?.reason || body?.detail || (response.status === 422 ? 'No full quote for this input' : 'Quote source unavailable');
      throw new Error(`${reason} (HTTP ${response.status})`);
    }
    requireMatch(body);
    return body;
  }

  function validAsset(asset) {
    return asset && address.test(asset.address) && typeof asset.symbol === 'string' && asset.symbol.length > 0 &&
      Number.isInteger(asset.decimals) && asset.decimals >= 0 && asset.decimals <= 255;
  }

  function sameAsset(actual, expected) {
    return actual && same(actual.address, expected.address) && actual.symbol === expected.symbol && actual.decimals === expected.decimals;
  }

  function checkQuote(q, book, route, terms) {
    const v3 = route.protocol === 'v3';
    requireMatch(q.kind === `${route.protocol.toUpperCase()}_EXACT_INPUT_PREVIEW` && q.executable === false &&
      q.chainId === book.chainId && same(v3 ? q.pool : q.poolId, route.poolId) && same(q.quoter, route.quoter) &&
      (v3 ? q.feePips : q.poolKey?.feePips) === route.feePips && q.direction === terms.direction &&
      sameAsset(q.tokenIn, terms.input) && sameAsset(q.tokenOut, terms.output) && q.amountInRaw === terms.amountInRaw &&
      q.slippageBps === terms.slippageBps && Number.isSafeInteger(q.blockNumber) && q.blockNumber >= 0 && hash.test(q.blockHash) &&
      typeof q.observedAt === 'string' && Number.isFinite(Date.parse(q.observedAt)));
    if (!v3) requireMatch(same(q.poolKey.currency0, [book.stock.address, book.settlement.address].map(a => a.toLowerCase()).sort()[0]) &&
      same(q.poolKey.currency1, [book.stock.address, book.settlement.address].map(a => a.toLowerCase()).sort()[1]));
    for (const raw of [q.expectedOutRaw, q.minimumOutRaw]) requireMatch(typeof raw === 'string' && /^[1-9]\d{0,77}$/.test(raw));
    requireMatch(BigInt(q.minimumOutRaw) === BigInt(q.expectedOutRaw) * BigInt(10000 - q.slippageBps) / 10000n);
    return q;
  }

  function rawAmount(text, decimals) {
    if (!/^(?:\d+(?:\.\d*)?|\.\d+)$/.test(text)) throw new Error('Enter a positive decimal amount.');
    const [whole, fraction = ''] = text.split('.');
    if (fraction.length > decimals) throw new Error(`Use at most ${decimals} decimal places.`);
    const raw = BigInt((whole || '0') + fraction.padEnd(decimals, '0'));
    if (raw === 0n || raw >= 2n ** 256n) throw new Error('Amount is outside the supported input range.');
    return raw.toString();
  }

  function node(tag, text) {
    const el = document.createElement(tag);
    if (text !== undefined) el.textContent = text;
    return el;
  }

  function facts(route, q) {
    const list = node('dl');
    const fields = [
      ['Protocol / pool ID', `${route.protocol.toUpperCase()} / ${route.poolId}`], ['Chain', q.chainId],
      ['Pay', formatTokenAmount(q.amountInRaw, q.tokenIn)], ['Expected receive', formatTokenAmount(q.expectedOutRaw, q.tokenOut)],
      ['Minimum receive', formatTokenAmount(q.minimumOutRaw, q.tokenOut)], ['Slippage', `${q.slippageBps} bps`],
      ['Pool fee', `${route.feePips / 10000}%`], ['Network fee', 'Unknown'], ['Price impact', 'Unknown'],
      ['Source / quoter', `Uniswap ${route.protocol} / ${route.quoter}`], ['Block', q.blockNumber],
      ['Block hash', q.blockHash], ['Observed at', q.observedAt], ['Expiry', 'Not supplied']
    ];
    for (const [label, value] of fields) list.append(node('dt', label), node('dd', value));
    return list;
  }

  function mount(book, root) {
    root.innerHTML = `<h2>Compare pool quotes</h2><form id="trade-form">
      <label>Direction<select id="trade-direction"><option value="BUY">Buy</option><option value="SELL">Sell</option></select></label>
      <label><span id="trade-unit"></span><input id="trade-amount" inputmode="decimal" maxlength="340" required autocomplete="off"></label>
      <label>Slippage (bps)<input id="trade-slippage" inputmode="numeric" maxlength="4" required autocomplete="off"></label>
      <button id="trade-refresh" type="submit">Get quotes</button></form>
      <p id="trade-status" role="status"></p><fieldset id="trade-routes"><legend>Choose a pool</legend></fieldset>
      <button type="button" id="trade-review-button" disabled>Review quote</button>
      <section id="trade-review" aria-label="Read-only quote review" tabindex="-1" hidden></section>`;
    const get = id => root.querySelector(`#trade-${id}`);
    const direction = get('direction'), amount = get('amount'), slippage = get('slippage');
    const status = get('status'), list = get('routes'), review = get('review'), reviewButton = get('review-button');
    let selected;
    const rows = book.routes.map(route => {
      const card = node('div');
      card.className = 'trade-route';
      const radio = node('input');
      radio.type = 'radio';
      radio.name = 'trade-pool';
      radio.value = route.poolId;
      radio.id = `trade-pool-${route.protocol}-${route.poolId.toLowerCase()}`;
      const label = node('label');
      label.append(radio, node('span', `${route.protocol.toUpperCase()} / ${route.poolId}`));
      const fee = node('small', `Pool fee ${route.feePips / 10000}%`);
      const result = node('p');
      const details = node('details');
      details.append(node('summary', 'Quote details'));
      card.append(label, fee, result, details);
      list.append(card);
      const row = { route, card, radio, result, details, quote: null };
      radio.onchange = () => { selected = row; closeReview(); };
      return row;
    });

    function closeReview() {
      WalletPanel.reset();
    LpAnalysis.reset();
      review.hidden = true;
      review.replaceChildren();
      reviewButton.disabled = !selected?.quote;
    }

    function invalidate(message) {
      quotes?.abort();
      for (const row of rows) {
        row.quote = null;
        row.radio.disabled = true;
        row.result.textContent = message;
        row.details.hidden = true;
        row.details.querySelector('dl')?.remove();
      }
      closeReview();
      status.textContent = 'Enter an amount and slippage, then request quotes.';
      get('unit').textContent = `Pay (${direction.value === 'BUY' ? book.settlement.symbol : book.stock.symbol})`;
    }
    const edit = () => invalidate('Awaiting quote');
    amount.oninput = slippage.oninput = direction.oninput = direction.onchange = edit;
    edit();

    reviewButton.onclick = () => {
      if (!selected?.quote) return;
      review.replaceChildren(node('h3', `${selected.quote.direction === 'BUY' ? 'Buy' : 'Sell'} ${book.stock.symbol} / ${book.localFork ? 'local fork review' : book.mainnetExecution === true ? 'mainnet review' : 'read-only review'}`), facts(selected.route, selected.quote));
      const wallet = node('section');
      review.append(wallet);
      if (book.localFork === true || book.mainnetExecution === true) {
        const {quote, route} = selected;
        const terms = {direction: quote.direction, input: quote.tokenIn, output: quote.tokenOut,
          amountInRaw: quote.amountInRaw, slippageBps: quote.slippageBps};
        import('/execution-wallet.js').then(module => {
          if (wallet.isConnected) module.show(wallet, quote, fresh => checkQuote(fresh, book, route, terms), quotes.signal, book.localFork === true);
        }).catch(() => { wallet.textContent = 'Execution wallet unavailable.'; });
      } else WalletPanel.show(wallet, selected.quote);
      review.hidden = false;
      review.focus();
    };

    get('form').onsubmit = async event => {
      event.preventDefault();
      invalidate('Awaiting quote');
      const buy = direction.value === 'BUY';
      const input = buy ? book.settlement : book.stock;
      let terms;
      try {
        const amountInRaw = rawAmount(amount.value, input.decimals);
        if (!/^\d{1,4}$/.test(slippage.value)) throw new Error('Enter whole basis points from 0 to 9999.');
        terms = { direction: direction.value, input, output: buy ? book.stock : book.settlement, amountInRaw, slippageBps: Number(slippage.value) };
      } catch (error) {
        status.textContent = error.message;
        return;
      }
      const { signal } = quotes = new AbortController();
      const query = new URLSearchParams({ direction: terms.direction, amountInRaw: terms.amountInRaw, slippageBps: terms.slippageBps });
      status.textContent = 'Requesting pool quotes...';
      get('refresh').textContent = 'Refresh quotes';
      await Promise.all(rows.map(async row => {
        row.result.textContent = 'Requesting quote...';
        const r = row.route;
        try {
          const body = await read(`/api/chains/${book.chainId}/${r.protocol}/pools/${r.poolId}/quote?${query}`, signal);
          if (signal.aborted) return;
          row.quote = checkQuote(body, book, r, terms);
          row.result.textContent = `Expected receive: ${formatTokenAmount(body.expectedOutRaw, terms.output)}`;
          row.details.append(facts(r, body));
          row.details.hidden = false;
          row.radio.disabled = false;
          reviewButton.disabled = !selected?.quote;
        } catch (error) {
          if (!signal.aborted) row.result.textContent = error.message;
        }
      }));
      if (signal.aborted) return;
      const valid = rows.filter(row => row.quote);
      const blocks = new Set(valid.map(({ quote }) => `${quote.blockNumber}/${quote.blockHash.toLowerCase()}`));
      let ordered = rows;
      if (valid.length > 1 && blocks.size === 1) {
        valid.sort((a, b) => {
          const delta = BigInt(b.quote.expectedOutRaw) - BigInt(a.quote.expectedOutRaw);
          return delta > 0n ? 1 : delta < 0n ? -1 : 0;
        });
        ordered = [...valid, ...rows.filter(row => !row.quote)];
      }
      const focused = document.activeElement;
      ordered.forEach((row, index) => {
        const current = list.children[index + 1];
        if (current !== row.card) list.insertBefore(row.card, current);
      });
      if (list.contains(focused) && document.activeElement !== focused) focused.focus({ preventScroll: true });
      status.textContent = `${valid.length} of ${rows.length} pools quoted.` +
        (blocks.size > 1 ? ' Different blocks; outputs are not ranked.' : valid.length > 1 ? ' Ranked by expected receive at the same block.' : '');
    };
  }

  async function show(candidate) {
    reset();
    const root = panel();
    const { signal } = session = new AbortController();
    root.textContent = 'Loading quote routes...';
    try {
      requireMatch(Number.isSafeInteger(candidate.chainId) && address.test(candidate.contractAddress));
      const book = await read(`/api/chains/${candidate.chainId}/tokens/${candidate.contractAddress}/quote-routes`, signal);
      if (signal.aborted) return;
      requireMatch(book.chainId === candidate.chainId && Array.isArray(book.routes));
      if (book.stock) requireMatch(same(book.stock.address, candidate.contractAddress));
      if (!book.routes.length) { LpAnalysis.unavailable(); root.textContent = 'No supported quote routes for this token.'; return; }
      requireMatch(validAsset(book.stock) && validAsset(book.settlement) && !same(book.stock.address, book.settlement.address));
      const keys = new Set();
      for (const r of book.routes) {
        requireMatch((r.protocol === 'v3' && address.test(r.poolId) || r.protocol === 'v4' && hash.test(r.poolId)) &&
          address.test(r.quoter) && Number.isInteger(r.feePips) && r.feePips >= 0 && r.feePips <= 1000000);
        requireMatch(!keys.has(r.poolId.toLowerCase()));
        keys.add(r.poolId.toLowerCase());
      }
      mount(book, root);
      LpAnalysis.show(book);
    } catch (error) {
      if (signal.aborted) return;
      const retry = node('button', 'Retry quote routes');
      retry.id = 'trade-retry';
      retry.onclick = () => show(candidate);
      root.replaceChildren(node('p', error.message), retry);
    }
  }
  return { show, reset };
})();
