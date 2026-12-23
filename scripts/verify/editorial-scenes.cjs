// Check the same catalog snapshot, frontend artwork and browser report as a single release.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const directory = path.join(root, 'frontend/public/assets/scenes');
const registry = path.join(root, 'backend/src/main/resources/asset-scenes.properties');
const report = JSON.parse(fs.readFileSync(process.argv[2], 'utf8'));
const entries = new Map();
for (const line of fs.readFileSync(registry, 'utf8').split(/\r?\n/)) {
  if (!line.trim() || line.startsWith('#')) continue;
  const match = /^(\d+\.0x[0-9a-f]{40})=([A-Z0-9]+)$/.exec(line);
  assert.ok(match && !entries.has(match[1]), `Invalid or duplicate entry: ${line}`);
  entries.set(match[1], match[2]);
}
assert.equal(new Set(entries.values()).size, entries.size);
assert.deepEqual(fs.readdirSync(directory).sort(), [...entries.values()].map(t => `${t.toLowerCase()}.svg`).sort());
const seen = new Set();
let rendered = 0;
for (const row of report.assets) {
  const key = `${row.chainId}.${row.contractAddress.toLowerCase()}`;
  assert.ok(!seen.has(key), key);
  seen.add(key);
  assert.equal(row.browser, 'PASS', row.ticker);
  if (entries.has(key)) {
    assert.equal(entries.get(key), row.ticker);
    if (row.background === 'EDITORIAL_ILLUSTRATION') rendered++;
    else assert.equal(row.background, 'WITHHELD_IDENTITY_CONFLICT', row.ticker);
  } else {
    assert.ok(['DEDICATED_IMAGE', 'DEDICATED_PATTERN'].includes(row.background), row.ticker);
  }
}
assert.ok([...entries.keys()].every(key => seen.has(key)), 'Registry contains an asset outside this snapshot');
assert.equal(report.total, seen.size);
console.log(`${rendered} rendered editorial illustrations (${entries.size} registered) across ${seen.size} asset headers at ${report.viewportWidth}px`);
