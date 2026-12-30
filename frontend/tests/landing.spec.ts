import { expect, test } from '@playwright/test';

test('landing page introduces the product and leads into markets', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: /Public markets, reframed onchain/ })).toBeVisible();
  await expect(page.getByRole('link', { name: /Explore markets/ }).first()).toHaveAttribute('href', '/markets');
  await expect(page.getByRole('heading', { name: 'More market context.' })).toBeVisible();
  await expect(page.getByRole('link', { name: /Open the market directory/ })).toHaveAttribute('href', '/markets');
  await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 1280);
});
