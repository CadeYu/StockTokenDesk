import { test, expect } from '@playwright/test';

for (const symbol of ['RBLX', 'TTWO']) {
  test(`open ${symbol} from the directory and return`, async ({page}) => {
    await page.goto('/');
    await expect(page.getByRole('status')).toContainText('205 candidates');
    await page.keyboard.press('/');
    const input = page.getByRole('searchbox');
    await expect(input).toBeFocused();
    await input.fill(symbol);
    await expect(page.locator('.row')).toHaveCount(1);
    await input.press('Enter');
    await expect(page.getByRole('heading', {name: symbol, exact:true})).toBeVisible();
    await page.reload();
    await expect(page.getByText('RHJ UID')).toBeVisible();
    await page.getByText('← Stock directory').click();
    await expect(input).toHaveValue(symbol);
  });
}

test('recover after a dependency failure and show empty results', async ({page}) => {
  await page.route('**/api/catalog?q=TTWO', route => route.fulfill({status:503}), {times:1});
  await page.goto('/?q=TTWO');
  await expect(page.locator('main').getByRole('alert')).toContainText('503');
  await page.getByRole('button', {name:'Retry'}).click();
  await expect(page.locator('.row')).toContainText('TTWO');
  await page.getByRole('searchbox').fill('no-such-rhj-token');
  await expect(page.getByRole('status')).toContainText('No matches');
});

test('market research stays on the independent frontend', async ({page}) => {
  const path = '/market/4663/0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8';
  await page.goto(path);
  await page.getByRole('link', {name: 'Pool discovery'}).click();
  await expect(page.getByText('Uniswap V3 pools created')).toBeVisible();
  await expect(page).toHaveURL(`http://127.0.0.1:3000${path}#discovery-title`);
  await page.getByRole('link', {name: 'LP analysis'}).click();
  await expect(page.locator('#lp-analysis')).toBeInViewport();
});

test('unknown contract and mismatched catalog identity cannot open a trading form', async ({page}) => {
  const path = '/market/4663/0x0000000000000000000000000000000000000000';
  await page.goto(path);
  await expect(page.getByText('Token not found in the current catalog.')).toBeVisible();
  const sample = await page.request.get('/api/catalog?q=RBLX');
  await page.route(`**/api/catalog${path.slice('/market'.length)}`, route => route.fulfill({response: sample}));
  await page.reload();
  await expect(page.locator('main').getByRole('alert')).toContainText('different market identity');
  await expect(page.locator('#trade')).toHaveCount(0);
});
