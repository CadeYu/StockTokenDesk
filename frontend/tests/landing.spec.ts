import { expect, test } from '@playwright/test';

test('landing page introduces the product and leads into markets', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: /Public markets, reframed onchain/ })).toBeVisible();
  await expect(page.getByRole('link', { name: /Explore markets/ }).first()).toHaveAttribute('href', '/markets');
  await expect(page.locator('.market-ticker')).toBeVisible();
  await expect(page.locator('.ticker-item')).toHaveCount(14);
  await expect(page.locator('.landing-motion-reel')).toBeVisible();
  await expect(page.locator('.reel-chart-line')).toBeVisible();
  await expect(page.getByRole('heading', { name: 'More market context.' })).toBeVisible();
  await expect(page.getByRole('link', { name: /Open the market directory/ })).toHaveAttribute('href', '/markets');
  const scrollWidth = await page.locator('body').evaluate((element) => element.scrollWidth);
  expect(scrollWidth).toBeLessThanOrEqual(1280);
});
