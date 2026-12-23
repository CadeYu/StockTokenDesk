// Internal source discovery only. Do not fetch artwork or change its publication status.
const assert = require('node:assert/strict');
const catalogOrigin = process.env.BASE_URL || 'http://127.0.0.1:8080';
const issuerUrl = 'https://api.robinhood.com/rhj/assets';

async function read(url) {
  const response = await fetch(url, {signal: AbortSignal.timeout(20000)});
  assert.ok(response.ok, `${url}: HTTP ${response.status}`);
  return response.json();
}

(async () => {
  const [{assets}, {candidates}] = await Promise.all([read(issuerUrl), read(`${catalogOrigin}/api/catalog`)]);
  assert.ok(candidates.length && assets.length);
  const queue = [...candidates];
  const rows = [];
  async function inspect() {
    while (queue.length) {
      const {chainId, contractAddress, ticker, rhjUid} = queue.shift();
      const matches = assets.filter(asset => asset.id === rhjUid && asset.tokenSymbol === ticker &&
        asset.deployments.some(d => d.chainId === chainId && d.contractAddress.toLowerCase() === contractAddress.toLowerCase()));
      const expected = `https://cdn.robinhood.com/ncw_assets/logos/${contractAddress.toLowerCase()}.png`;
      let state = matches.length !== 1 ? 'IDENTITY_UNCONFIRMED' : 'SOURCE_URL_UNCONFIRMED';
      if (matches.length === 1 && matches[0].logoUrl === expected) {
        try {
          const response = await fetch(expected, {method: 'HEAD', redirect: 'error', signal: AbortSignal.timeout(10000)});
          state = response.ok && response.headers.get('content-type') === 'image/png' ? 'PNG_HEADER_CONFIRMED' : 'PNG_HEADER_UNCONFIRMED';
        } catch { state = 'SOURCE_UNREACHABLE'; }
      }
      rows.push({chainId, contractAddress, ticker, state});
    }
  }
  await Promise.all(Array.from({length: 4}, inspect));
  rows.sort((a, b) => a.ticker.localeCompare(b.ticker));
  console.log(JSON.stringify({checkedAt: new Date().toISOString(), issuerUrl, issuerRows: assets.length,
    catalogRows: candidates.length, assets: rows}, null, 2));
})().catch(error => { console.error(error); process.exitCode = 1; });
