'use strict';

const byId = id => document.getElementById(id);
const search = byId('search');
const rows = byId('rows');
const addressPattern = /^0x[0-9a-f]{40}$/i;
const marketRoute = /^#market\/(\d+)\/(0x[0-9a-f]{40})$/i;
let activeRequest;
history.scrollRestoration = 'manual';

function element(tag, text, className) {
  const node = document.createElement(tag);
  node.textContent = text;
  if (className) node.className = className;
  return node;
}

function marketHash(candidate) {
  return `#market/${candidate.chainId}/${candidate.contractAddress.toLowerCase()}`;
}

function rowFor(candidate) {
  const link = document.createElement('a');
  link.className = 'row grid';
  link.href = location.pathname + marketHash(candidate);
  const identity = element('span', '');
  identity.append(element('span', candidate.ticker, 'ticker'), element('span', candidate.tokenName, 'sub'));
  identity.append(element('span', `Security mapping: ${candidate.mappingStatus.replaceAll('_', ' ').toLowerCase()}`, 'sub'));
  const reference = element('span', 'Unavailable', 'reference');
  reference.append(element('span', 'Underlying reference', 'sub'));
  const arrow = element('span', '\u203a', 'arrow');
  arrow.ariaHidden = 'true';
  link.append(identity, reference, element('span', 'View market detail', 'market'), arrow);
  return link;
}

async function showHistoricalPools(candidate, status, signal) {
  try {
    const response = await fetch('/historical-pools.json', {
      signal,
      integrity: 'sha256-VGJbzTyt6H9rOsxmDXnaeqG4CmWDcQ1PrmSNhT1msJw='
    });
    if (!response.ok) throw new Error('Discovery snapshot unavailable');
    const snapshot = await response.json();
    if (signal.aborted) return;
    const record = snapshot.tokens[candidate.contractAddress.toLowerCase()];
    if (snapshot.chainId !== candidate.chainId || !record || record.uid !== candidate.rhjUid.toLowerCase()) {
      status.textContent = 'No matching historical discovery record for this token.';
      return;
    }
    const counts = document.createElement('dl');
    for (const [label, count] of [['Uniswap V3 pools created', record.v3], ['Uniswap V4 pools initialized', record.v4]]) {
      if (!Number.isSafeInteger(count) || count < 0) throw new Error('Invalid historical count');
      counts.append(element('dt', label), element('dd', String(count)));
    }
    const cutoff = new Date(snapshot.cutoffTime).toISOString().replace('T', ' ').replace('.000Z', ' UTC');
    status.replaceChildren(counts,
      element('p', `Frozen research snapshot through block ${snapshot.cutoffBlock} (${cutoff}).`),
      element('p', 'Counts cover events returned for the scanned V3 factory and V4 pool manager. Current liquidity, quote availability and trading support require separate checks.'));
  } catch {
    if (!signal.aborted) status.textContent = 'Historical discovery data unavailable.';
  }
}

function showDetail(candidate, observedDate, signal) {
  byId('symbol').textContent = candidate.ticker;
  document.title = `${candidate.ticker} | StockTokenDesk`;
  const facts = document.createElement('dl');
  for (const [label, value] of [
    ['Snapshot observed', observedDate], ['Chain ID', candidate.chainId],
    ['Contract address', candidate.contractAddress], ['RHJ UID', candidate.rhjUid],
    ['Security mapping', candidate.mappingStatus.replaceAll('_', ' ').toLowerCase()],
    ['Underlying reference price', 'Unavailable']
  ]) facts.append(element('dt', label), element('dd', value));
  const discovery = document.createElement('section');
  const title = element('h2', 'Historical pool discovery');
  title.id = 'discovery-title';
  discovery.setAttribute('aria-labelledby', title.id);
  const status = element('div', 'Loading historical pool counts...');
  status.setAttribute('role', 'status');
  discovery.append(title, status);
  byId('facts').replaceChildren(element('p', candidate.tokenName), facts, discovery);
  void showHistoricalPools(candidate, status, signal);
  TradePanel.show(candidate);
}

function validateCatalog(data) {
  if (!['FOUND', 'NO_SNAPSHOT', 'NO_MATCH'].includes(data.status) ||
      !Array.isArray(data.candidates) ||
      (data.status !== 'NO_SNAPSHOT' && !/^\d{4}-\d{2}-\d{2}$/.test(data.observedDate))) {
    throw new Error('Invalid catalog response');
  }
  for (const item of data.candidates) {
    if (!Number.isSafeInteger(item.chainId) || !addressPattern.test(item.contractAddress) ||
        !['ticker', 'tokenName', 'rhjUid', 'mappingStatus'].every(key => typeof item[key] === 'string')) {
      throw new Error('Invalid catalog candidate');
    }
  }
}

async function load(restore = false) {
  TradePanel.reset();
  activeRequest?.abort();
  const request = new AbortController();
  activeRequest = request;
  const hash = location.hash;
  const match = hash.match(marketRoute);
  const query = search.value.trim();
  rows.replaceChildren();
  byId('count').textContent = '';
  byId('observed').textContent = '';
  byId('facts').replaceChildren();
  byId('retry').hidden = true;
  const notice = byId('notice');
  if (hash && !match) {
    notice.textContent = 'Invalid market link.';
    return;
  }
  notice.textContent = hash ? 'Loading token detail...' : 'Loading catalog...';
  const path = match ? `/${match[1]}/${match[2]}` : query ? `?${new URLSearchParams({q: query})}` : '';
  try {
    const response = await fetch(`/api/catalog${path}`, {signal: request.signal, cache: 'no-store'});
    if (request.signal.aborted) return;
    if (match && response.status === 404) {
      notice.textContent = 'Token not found in the current catalog.';
      return;
    }
    if (!response.ok) throw new Error(`Catalog HTTP ${response.status}`);
    const data = await response.json();
    if (request.signal.aborted) return;
    validateCatalog(data);
    if (data.status === 'NO_SNAPSHOT') {
      notice.textContent = 'No catalog snapshot has been published.';
      byId('retry').hidden = false;
      return;
    }
    if (match) {
      if (data.candidates.length !== 1 || marketHash(data.candidates[0]) !== hash.toLowerCase()) {
        throw new Error('Detail identity mismatch');
      }
      showDetail(data.candidates[0], data.observedDate, request.signal);
      notice.textContent = '';
      return;
    }
    rows.replaceChildren(...data.candidates.map(rowFor));
    const count = rows.childElementCount;
    byId('count').textContent = `${count} ${count === 1 ? 'candidate' : 'candidates'}`;
    byId('observed').textContent = `Snapshot observed ${data.observedDate}`;
    notice.textContent = count ? '' : query ? 'No matches. Try another ticker or token name.' : 'The published catalog is empty.';
    if (restore && history.state?.row) {
      const row = Array.from(rows.children).find(link => link.hash === history.state.row);
      (row ?? search).focus({preventScroll: true});
      window.scrollTo(0, history.state.y);
    }
  } catch {
    if (request.signal.aborted) return;
    notice.textContent = hash ? 'Could not load token detail.' : 'Could not load the catalog.';
    byId('retry').hidden = false;
  }
}

function route() {
  const detail = Boolean(location.hash);
  byId('directory').hidden = detail;
  byId('detail').hidden = !detail;
  search.value = new URLSearchParams(location.search).get('q') ?? '';
  document.title = `${detail ? 'Token detail' : 'Stock directory'} | StockTokenDesk`;
  if (detail) {
    byId('symbol').textContent = 'Token detail';
    byId('symbol').focus({preventScroll: true});
    window.scrollTo(0, 0);
  }
  load(true);
}

function plainClick(event) {
  return event.button === 0 && !event.ctrlKey && !event.metaKey && !event.altKey && !event.shiftKey;
}

rows.addEventListener('click', event => {
  const link = event.target.closest('a');
  if (!link || !plainClick(event)) return;
  event.preventDefault();
  history.replaceState({row: link.hash, y: window.scrollY}, '');
  history.pushState({fromDirectory: true}, '', link.href);
  route();
});

byId('back').addEventListener('click', event => {
  if (!plainClick(event) || !history.state?.fromDirectory) return;
  event.preventDefault();
  history.back();
});

search.addEventListener('input', () => {
  const url = new URL(location.href);
  if (search.value) url.searchParams.set('q', search.value);
  else url.searchParams.delete('q');
  history.replaceState(null, '', url);
  load();
});

byId('retry').addEventListener('click', () => load(true));
window.addEventListener('popstate', route);
document.addEventListener('keydown', event => {
  if (location.hash || event.isComposing || event.ctrlKey || event.metaKey || event.altKey) return;
  if (event.key === '/' && document.activeElement !== search) {
    event.preventDefault();
    search.focus();
  } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    const links = Array.from(rows.children);
    if (!links.length) return;
    event.preventDefault();
    const step = event.key === 'ArrowDown' ? 1 : -1;
    const index = links.indexOf(document.activeElement) + step;
    links[Math.max(0, Math.min(index, links.length - 1))].focus();
  } else if (event.key === 'Enter' && document.activeElement === search) {
    rows.firstElementChild?.click();
  }
});
route();
