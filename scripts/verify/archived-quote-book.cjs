const assert = require('node:assert/strict');

// Replay only pools for which the scenario has a captured quote, regardless of catalog size.
module.exports = async function archivedQuoteBook(page, poolIds, overrides = {}) {
  // The archived quote samples contain no activity observation.
  await page.route('**/pool-activity?*', route => route.fulfill({status: 503}));
  await page.route('**/quote-routes', async route => {
    const response = await route.fetch();
    assert.ok(response.ok(), 'Expected a route book from the local API');
    const book = await response.json();
    const routes = poolIds.map(id => {
      const pool = book.routes.find(candidate => candidate.poolId.toLowerCase() === id.toLowerCase());
      assert.ok(pool, `Missing archived pool ${id}`);
      return pool;
    });
    await route.fulfill({json: {...book, ...overrides, routes}});
  });
};
