window.LpAnalysis = (() => {
  'use strict';
  const get = id => document.getElementById(`lp-${id}`);
  const form = get('form');
  const status = get('result').querySelector('[role=status]');
  const timeSummary = get('time-summary');
  const decimal = /^\d+(?:\.\d+)?$/;
  const eventSelect = get('event');
  const eventWindow = get('event-window');
  const sample = get('event-sample');
  const comparison = get('comparison');
  const comparisonRows = comparison.tBodies[0];
  let events = new Map();
  let eventRequest;
  let request;
  let requestVersion = 0;

  function clear() {
    request?.abort();
    requestVersion++;
    comparison.hidden = true;
    comparisonRows.replaceChildren();
    status.textContent = '';
    timeSummary.textContent = '';
    sample.textContent = '';
    sample.hidden = true;
    get('swaps').replaceChildren();
    for (const input of form.querySelectorAll('input, select')) input.setCustomValidity('');
  }
  function detachEvent() {
    get('compare').hidden = true;
    eventSelect.value = '';
    eventWindow.value = 'before';
    get('event-details').hidden = true;
    get('event-source').removeAttribute('href');
    get('event-time').removeAttribute('datetime');
    get('event-time').textContent = '';
  }

  function invalidate(event) {
    clear();
    if (event.target.matches('#lp-from-time, #lp-to-time, #lp-timezone')) detachEvent();
  }
  form.addEventListener('input', invalidate);
  form.addEventListener('change', invalidate);
  form.addEventListener('reset', () => { clear(); detachEvent(); });

  function eventBounds(event, side) {
    const start = Date.parse(event.occurredAt) - (side === 'before' ? 300000 : 0);
    return {fromTime: new Date(start).toISOString(), toTime: new Date(start + 299000).toISOString()};
  }

  function applyEventWindow() {
    const event = events.get(eventSelect.value);
    if (!event) return detachEvent();
    const {fromTime, toTime} = eventBounds(event, eventWindow.value);
    get('compare').hidden = false;
    get('timezone').value = 'UTC';
    get('from-time').value = wallTime(Date.parse(fromTime), 'UTC');
    get('to-time').value = wallTime(Date.parse(toTime), 'UTC');
    get('event-time').dateTime = event.occurredAt;
    get('event-time').textContent = wallTime(Date.parse(event.occurredAt), 'UTC').replace('T', ' ');
    get('event-source').href = event.sourceUrl;
    get('event-details').hidden = false;
  }
  eventSelect.addEventListener('change', applyEventWindow);
  eventWindow.addEventListener('change', applyEventWindow);

  async function loadEvents(book) {
    eventRequest?.abort();
    const {signal} = eventRequest = new AbortController();
    const message = get('events-status');
    const retry = get('events-retry');
    retry.hidden = true;
    eventSelect.disabled = true;
    message.textContent = 'Loading market events...';
    try {
      const response = await fetch(`/api/chains/${book.chainId}/tokens/${book.stock.address}/events`, {signal});
      if (!response.ok) throw new Error();
      const rows = await response.json();
      if (signal.aborted) return;
      const indexed = new Map();
      for (const row of rows) {
        if (!row.id || !row.title || indexed.has(String(row.id)) || !/(Z|[+-]\d\d:\d\d)$/i.test(row.occurredAt) ||
            Date.parse(row.occurredAt) % 1000 !== 0 || new URL(row.sourceUrl).protocol !== 'https:') throw new Error();
        indexed.set(String(row.id), row);
      }
      events = indexed;
      for (const [id, row] of events) eventSelect.add(new Option(row.title, id));
      eventSelect.disabled = !events.size;
      message.textContent = events.size ? '' : 'No confirmed filing events for this token.';
    } catch {
      if (signal.aborted) return;
      message.textContent = 'Market events unavailable. You can still enter a time window.';
      retry.hidden = false;
    }
  }

  function reset() {
    eventRequest?.abort();
    events.clear();
    form.reset();
    eventSelect.options.length = 1;
    eventSelect.disabled = true;
    get('events-status').textContent = '';
    get('events-retry').hidden = true;
    get('events-retry').onclick = null;
    form.onsubmit = null;
    get('pool').replaceChildren();
    form.hidden = true;
    get('panel').hidden = true;
  }

  function unavailable() {
    get('panel').hidden = false;
    status.textContent = 'No V3 pool is configured for LP analysis for this token.';
  }

  function wallTime(milliseconds, zone) {
    const formatter = new Intl.DateTimeFormat('en-CA', {
      timeZone: zone, year: 'numeric', month: '2-digit', day: '2-digit',
      hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23'
    });
    const parts = Object.fromEntries(formatter.formatToParts(milliseconds).map(p => [p.type, p.value]));
    return `${parts.year}-${parts.month}-${parts.day}T${parts.hour}:${parts.minute}:${parts.second}`;
  }

  function instant(input, zone) {
    const wall = input.value.length === 16 ? `${input.value}:00` : input.value;
    const nominal = Date.parse(`${wall}Z`);
    if (Number.isFinite(nominal)) {
      // The offsets on either side of a transition give both possible instants in a fold.
      const candidates = new Set();
      for (const delta of [-86400000, 86400000]) {
        const probe = nominal + delta;
        const offset = Date.parse(`${wallTime(probe, zone)}Z`) - probe;
        const candidate = nominal - offset;
        if (wallTime(candidate, zone) === wall) candidates.add(candidate);
      }
      if (candidates.size === 1) return new Date([...candidates][0]).toISOString();
      input.setCustomValidity(candidates.size ? 'Ambiguous local time. Select UTC and enter the intended instant.'
        : 'This local time does not exist. Select UTC or choose another time.');
    } else input.setCustomValidity('Enter a valid date and time.');
  }

  get('presets').addEventListener('click', event => {
    const hours = event.target.dataset.hours;
    if (!hours) return;
    clear();
    detachEvent();
    const end = Math.floor(Date.now() / 1000) * 1000;
    const zone = get('timezone').value;
    get('from-time').value = wallTime(end - Number(hours) * 3600000, zone);
    get('to-time').value = wallTime(end, zone);
  });

  function terms() {
    const timezone = get('timezone').value;
    const fromTime = instant(get('from-time'), timezone);
    const toTime = instant(get('to-time'), timezone);
    const lower = get('lower').value, upper = get('upper').value;
    for (const id of ['lower', 'upper']) {
      const value = get(id).value;
      if (!decimal.test(value) || !/[1-9]/.test(value)) get(id).setCustomValidity('Enter a positive decimal price.');
    }
    if (fromTime && toTime && fromTime > toTime) get('to-time').setCustomValidity('End date and time must be at or after the start.');
    if (Date.parse(toTime) - Date.parse(fromTime) > 7 * 86400000) get('to-time').setCustomValidity('Choose a window of seven days or less.');
    if (!form.reportValidity()) return;
    const scale = Math.max(...[lower, upper].map(value => (value.split('.')[1] || '').length));
    const scaled = value => { const [whole, fraction = ''] = value.split('.'); return BigInt(whole + fraction.padEnd(scale, '0')); };
    if (scaled(lower) >= scaled(upper)) {
      get('upper').setCustomValidity('Upper price must exceed lower price.');
      form.reportValidity();
      return;
    }
    return new URLSearchParams({fromTime, toTime, lower, upper});
  }

  const coverageLabels = {COMPLETE: 'Complete coverage.', PARTIAL: 'Partial coverage.',
    REORG_PENDING: 'Reorg pending.', TIME_COVERAGE_UNKNOWN: 'Time coverage unknown.'};

  function validateAnalysis(data) {
    const {coverage, gaps, insideCount, outsideCount, unclassifiedCount, swaps} = data;
    const integer = value => Number.isSafeInteger(value) && value >= 0 || typeof value === 'string' && /^\d+$/.test(value);
    const invalid = () => { throw new Error('Invalid range analysis response.'); };
    if (!Object.hasOwn(coverageLabels, coverage) || !Array.isArray(gaps) || !Array.isArray(swaps)) invalid();
    if (coverage === 'COMPLETE' && (gaps.length || ![insideCount, outsideCount, unclassifiedCount].every(integer))) invalid();
    for (const gap of gaps) if (!integer(gap.from) || !integer(gap.to)) invalid();
    for (const swap of coverage === 'COMPLETE' || coverage === 'PARTIAL' ? swaps : []) {
      const unclassified = swap.executionPrice === null && swap.inRange === null;
      if (!integer(swap.height) || !integer(swap.logIndex) || !/^0x[\da-f]{64}$/i.test(swap.transactionHash) ||
          ![swap.stockAmountRaw, swap.settlementAmountRaw].every(value => typeof value === 'string' && /^-?\d+$/.test(value)) ||
          (!unclassified && (!decimal.test(swap.executionPrice) || typeof swap.inRange !== 'boolean'))) invalid();
    }
  }

  function totalSwaps(data) {
    return BigInt(data.insideCount) + BigInt(data.outsideCount) + BigInt(data.unclassifiedCount);
  }

  function render(data, book, unit) {
    const {coverage, gaps, swaps, insideCount, outsideCount, unclassifiedCount} = data;
    const complete = coverage === 'COMPLETE';
    const content = document.createDocumentFragment();
    let summary = coverageLabels[coverage];
    if (complete) {
      summary += ` Inside range: ${insideCount}. Outside range: ${outsideCount}. Unclassified: ${unclassifiedCount}.`;
      if (!swaps.length && totalSwaps(data) === 0n) summary += ' No swaps in this window.';
    } else summary += ' Window totals unavailable.';
    for (const gap of gaps) {
      const p = document.createElement('p');
      p.textContent = `Coverage gap: blocks ${gap.from} to ${gap.to}.`;
      content.append(p);
    }
    for (const swap of coverage === 'COMPLETE' || coverage === 'PARTIAL' ? swaps : []) {
      const unclassified = swap.executionPrice === null && swap.inRange === null;
      const card = document.createElement('dl');
      for (const [label, value] of [
        ['Execution price', unclassified ? 'Unavailable (zero or same-sign amounts)' : `${swap.executionPrice} ${unit}`],
        ['Range', unclassified ? 'Unclassified' : swap.inRange ? 'Inside range' : 'Outside range'],
        ...[[swap.stockAmountRaw, book.stock], [swap.settlementAmountRaw, book.settlement]].map(([raw, asset]) => {
          const amount = BigInt(raw);
          const direction = amount > 0n ? 'Pool received' : amount < 0n ? 'Pool paid' : 'No transfer';
          return [direction, formatTokenAmount(raw.replace(/^-/, ''), asset)];
        }),
        ['Block', swap.height], ['Transaction hash', swap.transactionHash], ['Log index', swap.logIndex]
      ]) {
        const dt = document.createElement('dt'), dd = document.createElement('dd');
        dt.textContent = label;
        dd.textContent = value;
        card.append(dt, dd);
      }
      content.append(card);
    }
    get('swaps').replaceChildren(content);
    status.textContent = summary;
    if (complete && eventSelect.value) {
      sample.textContent = `Event window sample size: ${totalSwaps(data)} swaps.`;
      sample.hidden = false;
    }
  }

  async function loadAnalysis(book, pool, query, signal) {
    const path = `/api/chains/${book.chainId}/v3/pools/${pool}/range-analysis/time`;
    const response = await fetch(`${path}?${query}`, {signal, cache: 'no-store', headers: {Accept: 'application/json'}});
    if (!response.ok) throw new Error(`Range analysis unavailable (HTTP ${response.status}).`);
    const data = await response.json();
    const {analysis, resolvedFromBlock, resolvedToBlock, normalizedFromTime, normalizedToTime} = data;
    for (const [field, normalized] of [['fromTime', normalizedFromTime], ['toTime', normalizedToTime]]) {
      if (data[field] !== query.get(field) || Date.parse(normalized) !== Date.parse(query.get(field))) {
        throw new Error('Response time window does not match this request.');
      }
    }
    if (analysis?.chainId !== book.chainId || analysis.pool.toLowerCase() !== pool.toLowerCase() ||
        analysis.lower !== query.get('lower') || analysis.upper !== query.get('upper')) {
      throw new Error('Range analysis response does not match this request.');
    }
    const unresolved = resolvedFromBlock === null && resolvedToBlock === null;
    if (!unresolved && (![resolvedFromBlock, resolvedToBlock].every(Number.isSafeInteger) ||
        resolvedFromBlock < 0 || resolvedToBlock < resolvedFromBlock)) {
      throw new Error('Invalid resolved block range.');
    }
    validateAnalysis(analysis);
    return data;
  }

  function grossTradedAmounts(analysis, book) {
    if (totalSwaps(analysis) !== BigInt(analysis.swaps.length)) {
      throw new Error('Swap count does not match the window total.');
    }
    for (const role of ['stock', 'settlement']) {
      const asset = analysis[role];
      const expected = book[role];
      if (typeof asset?.address !== 'string' || !/^0x[0-9a-f]{40}$/i.test(asset.address) ||
          asset.address.toLowerCase() !== expected.address.toLowerCase() ||
          !Number.isInteger(asset.decimals) || asset.decimals < 0 || asset.decimals > 255 ||
          asset.decimals !== expected.decimals) {
        throw new Error(`Invalid ${role} asset for this window.`);
      }
    }
    let stock = 0n;
    let settlement = 0n;
    for (const swap of analysis.swaps) {
      const stockRaw = BigInt(swap.stockAmountRaw);
      const settlementRaw = BigInt(swap.settlementAmountRaw);
      stock += stockRaw < 0n ? -stockRaw : stockRaw;
      settlement += settlementRaw < 0n ? -settlementRaw : settlementRaw;
    }
    return [formatTokenAmount(String(stock), book.stock), formatTokenAmount(String(settlement), book.settlement)];
  }

  async function compareWindows(event, query, load, signal, book) {
    comparison.hidden = false;
    comparison.caption.textContent = `Event window comparison: ${event.title}`;
    await Promise.all(['before', 'after'].map(async side => {
      const {fromTime, toTime} = eventBounds(event, side);
      const windowQuery = new URLSearchParams(query);
      windowQuery.set('fromTime', fromTime);
      windowQuery.set('toTime', toTime);
      const row = comparisonRows.insertRow();
      const label = document.createElement('th');
      label.scope = 'row';
      label.textContent = side === 'before' ? 'Before acceptance' : 'After (including acceptance)';
      row.append(label);
      row.insertCell().textContent = fromTime;
      row.insertCell().textContent = toTime;
      const coverage = row.insertCell();
      coverage.colSpan = 7;
      coverage.textContent = 'Loading...';
      try {
        const {analysis} = await load(windowQuery);
        if (signal.aborted) return;
        coverage.textContent = coverageLabels[analysis.coverage];
        if (analysis.coverage === 'COMPLETE') {
          const amounts = grossTradedAmounts(analysis, book);
          coverage.colSpan = 1;
          for (const count of [totalSwaps(analysis), analysis.insideCount, analysis.outsideCount, analysis.unclassifiedCount]) {
            row.insertCell().textContent = String(count);
          }
          for (const amount of amounts) row.insertCell().textContent = amount;
        } else coverage.textContent += ' Window totals unavailable.';
      } catch (error) {
        if (!signal.aborted) coverage.textContent = `Window totals unavailable. ${error.message} Submit again to retry.`;
      }
    }));
    if (!signal.aborted) status.textContent = 'Event window comparison ready.';
  }

  function show(book) {
    const pools = book.routes.filter(route => route.protocol === 'v3');
    if (!pools.length) return unavailable();
    const unit = `${book.settlement.symbol} / ${book.stock.symbol}`;
    for (const label of form.querySelectorAll('.lp-unit')) label.textContent = `(${unit})`;
    for (const route of pools) get('pool').add(new Option(`${route.poolId} (${route.feePips / 10000}%)`, route.poolId));
    get('panel').hidden = form.hidden = false;
    loadEvents(book);
    get('events-retry').onclick = () => loadEvents(book);
    form.onsubmit = async event => {
      event.preventDefault();
      clear();
      const query = terms();
      if (!query) return;
      const version = requestVersion;
      const {signal} = request = new AbortController();
      const pool = get('pool').value;
      const load = terms => loadAnalysis(book, pool, terms, signal);
      if (event.submitter === get('compare')) {
        const selected = events.get(eventSelect.value);
        if (!selected) return;
        status.textContent = 'Loading event window comparison...';
        return compareWindows(selected, query, load, signal, book);
      }
      status.textContent = 'Loading range analysis...';
      try {
        const {analysis, normalizedFromTime, normalizedToTime, resolvedFromBlock, resolvedToBlock} = await load(query);
        if (signal.aborted || version !== requestVersion) return;
        render(analysis, book, unit);
        timeSummary.textContent = `Normalized UTC: ${normalizedFromTime} to ${normalizedToTime}. ` +
          (resolvedFromBlock === null ? 'Resolved blocks unavailable.' : `Resolved blocks: ${resolvedFromBlock} to ${resolvedToBlock}.`);
      } catch (error) {
        if (!signal.aborted && version === requestVersion) status.textContent = `${error.message} Submit again to retry.`;
      }
    };
  }
  return {show, reset, unavailable};
})();
