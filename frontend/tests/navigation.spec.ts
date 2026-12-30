import { expect, test } from '@playwright/test';

test('top navigation exposes the read-only application mode', async ({ page }) => {
  await page.goto('/markets');
  await expect(page.getByLabel('Application status')).toContainText('Read-only');
  await expect(page.getByLabel('Connected network')).toContainText('Robinhood Chain');
});

test('top navigation switches between protocol surfaces', async ({ page }) => {
  const pages = [
    { href: '/markets', heading: 'Markets', label: 'Markets' },
    { href: '/pools', heading: 'Pool explorer', label: 'Pools' },
    { href: '/perps', heading: 'Perpetuals', label: 'Perps' },
    { href: '/portfolio', heading: 'Portfolio', label: 'Portfolio' },
  ];

  await page.goto('/pools');
  for (const item of pages) {
    await page.getByRole('link', { name: item.label, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`${item.href === '/' ? '\\/$' : item.href + '\\/?$'}`));
    await expect(page.getByRole('heading', { name: item.heading, exact: true })).toBeVisible();
    await expect(page.getByRole('link', { name: item.label, exact: true })).toHaveAttribute('aria-current', 'page');
  }
});

test('market detail keeps Markets selected in the global shell', async ({ page }) => {
  await page.goto('/market/4663/0x0000000000000000000000000000000000000001');
  await expect(page.getByRole('link', { name: 'Markets', exact: true })).toHaveAttribute('aria-current', 'page');
  await expect(page.getByRole('link', { name: 'Pools', exact: true })).not.toHaveAttribute('aria-current', 'page');
});

test('admin workbenches share the global shell and neutral surface', async ({ page }) => {
  for (const route of ['/admin/reviews', '/admin/security-reviews', '/admin/financial-coverage']) {
    await page.goto(route);
    await expect(page.getByRole('link', { name: 'Markets', exact: true })).toBeVisible();
    await expect(page.locator('main.review-console, main.coverage-console')).toBeVisible();
    const background = await page.locator('main.review-console, main.coverage-console').evaluate((element) => getComputedStyle(element).backgroundColor);
    expect(background).toBe('rgba(0, 0, 0, 0)');
  }
});

test('dependency errors use the shared workbench notice', async ({ page }) => {
  await page.route('**/api/catalog?q=', route => route.fulfill({ status: 503, body: 'unavailable' }));
  await page.goto('/markets');
  const notice = page.locator('.system-notice-error');
  await expect(notice).toContainText('Catalog unavailable');
  await expect(notice).toContainText('503');
  await expect(notice.getByRole('button', { name: 'Retry' })).toBeVisible();
});
