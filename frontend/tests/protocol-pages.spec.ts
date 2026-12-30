import { expect, test } from '@playwright/test';

test('protocol workspaces expose truthful module states', async ({ page }) => {
  const cases = [
    { path: '/pools', title: 'Pool explorer', module: 'Pool discovery', state: 'Ready' },
    { path: '/perps', title: 'Perpetuals', module: 'Long / short split', state: 'Review required' },
    { path: '/portfolio', title: 'Portfolio', module: 'Wallet positions', state: 'Planned' },
  ];

  for (const item of cases) {
    await page.goto(item.path);
    await expect(page.getByRole('heading', { name: item.title, exact: true })).toBeVisible();
    await expect(page.getByText(item.module, { exact: true })).toBeVisible();
    await expect(page.locator('.surface-card').filter({ hasText: item.module }).getByText(item.state, { exact: true })).toBeVisible();
    await expect(page.getByRole('link', { name: /Browse markets|Explore markets/ })).toBeVisible();
  }
});
