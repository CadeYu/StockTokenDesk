const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const origin = process.env.STOCKDESK_URL || 'http://127.0.0.1:8080';
(async () => {
  const browser = await chromium.launch({channel: 'chrome'});
  try {
    const page = await browser.newPage({viewport: {width: 390, height: 844}});
    const search = page.locator('#search');
    await page.goto(origin);
    await page.locator('#count').getByText('205 candidates').waitFor();
    await page.keyboard.press('/');
    assert.equal(await search.evaluate(input => input === document.activeElement), true);
    await search.fill('RBLX');
    await page.locator('#rows .row:only-child').waitFor();
    await page.keyboard.press('Enter');
    await page.locator('#symbol').getByText('RBLX').waitFor();
    await page.locator('#back').click();
    await page.locator('#rows .row:only-child').waitFor();
    assert.equal(await search.inputValue(), 'RBLX');
    await search.fill('no-such-rhj-token');
    await page.getByText(/No matches/).waitFor();
    await page.route('**/api/catalog?q=TTWO', route => route.fulfill({status: 503}), {times: 1});
    await search.fill('TTWO');
    await page.locator('#retry').click();
    await page.locator('#rows .row:only-child').getByText('TTWO', {exact: true}).waitFor();
    await page.goto(`${origin}/#market/4663/0x${'0'.repeat(40)}`);
    await page.getByText('Token not found in the current catalog.').waitFor();
    console.log('PASS catalog keyboard search, return, no match, retry and unknown contract');
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
