// Run the directory regression suite from any working directory.
const { spawnSync } = require('node:child_process');
const path = require('node:path');
const result = spawnSync('npm', ['run', 'test:e2e', '--', 'catalog.spec.ts'], {
  cwd: path.resolve(__dirname, '../../frontend'), stdio: 'inherit'
});
if (result.error) throw result.error;
process.exitCode = result.status ?? 1;
