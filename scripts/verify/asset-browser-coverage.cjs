// Browser acceptance for the asset header, not a design or licensing review.
const { chromium } = require('node:module').createRequire(require.resolve('../../frontend/package.json'))('@playwright/test');
const assert = require('node:assert/strict');
const origin = new URL(process.env.STOCKDESK_URL || 'http://127.0.0.1:3000').origin;

async function inspect(page, token) {
  const key = `${token.chainId}/${token.contractAddress}`;
  const path = `/api/catalog/${key}/homepage`;
  const [response] = await Promise.all([
    page.waitForResponse(r => new URL(r.url()).pathname === path),
    page.goto(`${origin}/market/${key}`, {waitUntil: 'domcontentloaded'})
  ]);
  assert.equal(response.status(), 200);
  const {token: identity, presentation, editorialSceneSrc, issuerIdentityConflict} = await response.json();
  assert.equal(identity.contractAddress.toLowerCase(), token.contractAddress.toLowerCase());
  assert.equal(identity.chainId, token.chainId);
  assert.equal(identity.ticker, token.ticker);
  await page.getByRole('region', {name: 'Asset data status'}).waitFor();
  const header = page.locator('.asset-overview');
  const mark = header.getByLabel(`${token.ticker} asset mark`, {exact: true});
  await mark.waitFor();
  if (presentation.logoSrc) {
    const logo = mark.locator('img');
    assert.equal(await logo.getAttribute('src'), presentation.logoSrc);
    assert.ok(await logo.evaluate(async img => { await img.decode(); return img.naturalWidth > 0; }));
  } else {
    assert.equal(await mark.innerText(), token.ticker.slice(0, 1));
  }
  if (issuerIdentityConflict) {
    assert.equal(identity.mappingStatus, 'REVIEW_REQUIRED');
    assert.equal(editorialSceneSrc, null);
    assert.equal(presentation.logoSrc, null);
    assert.equal(await header.locator('.asset-editorial-scene').count(), 0);
  }
  const background = await header.evaluate(async (root, {motif, editorialSceneSrc}) => {
    const cls = `motif-${motif.toLowerCase()}`;
    if (!root.classList.contains(cls)) throw Error('Unexpected rendered motif');
    const scene = root.querySelector('.asset-editorial-scene');
    if (editorialSceneSrc) {
      if (!scene || scene.getAttribute('src') !== editorialSceneSrc) throw Error('Incorrect editorial scene');
      await scene.decode();
      const box = scene.getBoundingClientRect();
      const title = root.querySelector('.asset-identity').getBoundingClientRect();
      if (!box.width || !box.height || box.left < 0 || box.right > innerWidth ||
          (box.left < title.right && box.right > title.left && box.top < title.bottom && box.bottom > title.top)) {
        throw Error('Editorial scene outside layout or covering identity');
      }
      return 'EDITORIAL_ILLUSTRATION';
    }
    if (scene) throw Error('Unexpected editorial scene');
    const art = root.querySelector('.asset-backdrop-art');
    if (art) { await art.decode(); return 'DEDICATED_IMAGE'; }
    const shape = root.querySelector('.asset-motif-shape');
    const pattern = () => getComputedStyle(shape).backgroundImage;
    const rendered = pattern();
    root.classList.remove(cls);
    try { return rendered !== pattern() ? 'DEDICATED_PATTERN' : 'SHARED_PATTERN'; }
    finally { root.classList.add(cls); }
  }, {motif: presentation.motif, editorialSceneSrc});
  if (issuerIdentityConflict) assert.equal(background, 'SHARED_PATTERN');
  return {background: issuerIdentityConflict ? 'WITHHELD_IDENTITY_CONFLICT' : background, logo: presentation.logoSrc ? 'DECODED' : 'IDENTITY_MARK', browser: 'PASS'};
}

(async () => {
  const response = await fetch(`${origin}/api/catalog`);
  assert.ok(response.ok);
  const {candidates} = await response.json();
  assert.ok(candidates.length > 0);
  const tokens = [...candidates];
  const width = Number(process.env.VIEWPORT_WIDTH || 1280);
  assert.ok(Number.isInteger(width) && width >= 320 && width <= 3840);
  const browser = await chromium.launch({channel: 'chrome'});
  const rows = [];
  try {
    await Promise.all(Array.from({length: Math.min(4, tokens.length)}, async () => {
      const page = await browser.newPage({viewport: {width, height: 900}});
      page.setDefaultTimeout(10000);
      while (tokens.length) {
        const {chainId, contractAddress, ticker} = tokens.shift();
        const identity = {chainId, contractAddress, ticker};
        try { rows.push({...identity, ...await inspect(page, identity)}); }
        catch (error) { rows.push({...identity, browser: 'FAIL', reason: error.message}); }
      }
    }));
  } finally { await browser.close(); }
  rows.sort((a,b) => a.ticker.localeCompare(b.ticker) || a.contractAddress.localeCompare(b.contractAddress));
  console.log(JSON.stringify({checkedAt: new Date().toISOString(), viewportWidth: width, total: rows.length, assets: rows}, null, 2));
  if (rows.some(row => row.browser !== 'PASS')) process.exitCode = 1;
})().catch(error => {console.error(error); process.exitCode = 1;});
