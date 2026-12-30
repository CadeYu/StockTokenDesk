import { expect, test } from '@playwright/test';

const routes = ['/', '/markets', '/pools', '/perps', '/portfolio', '/admin/reviews', '/admin/security-reviews', '/admin/financial-coverage'];

for (const route of routes) {
  test(`${route} stays readable at mobile width`, async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto(route);
    await expect(page.getByRole('link', { name: 'Markets', exact: true })).toBeVisible();
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390);
    await expect(page.locator('body')).toHaveJSProperty('clientWidth', 390);
  });
}
