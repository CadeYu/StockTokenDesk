// Serve captured RPC evidence to PoolIndexCli on loopback for repeatable time-window acceptance.
const http = require('node:http');
const fixture = process.argv[2]
  ? JSON.parse(require('node:zlib').gunzipSync(require('node:fs').readFileSync(process.argv[2])))
  : require('../../backend/src/test/resources/market/rblx-time-window.json');
const blocks = new Map(fixture.headers.map(block => [block.number, block]));
const hashes = new Set(fixture.headers.map(block => block.hash));
const swapTopic = '0xc42079f94a6350d7e6235f29174924f928cc2ac818eb64fed8004e115fbcca67';

function replay(method, params) {
  if (method === 'eth_chainId') return `0x${fixture.chainId.toString(16)}`;
  if (method === 'eth_getBlockByNumber' && blocks.has(params[0])) return blocks.get(params[0]);
  if (method === 'eth_getLogs') {
    const [filter] = params;
    if (filter.address === fixture.pool && hashes.has(filter.blockHash) && filter.topics?.[0] === swapTopic) {
      return fixture.swaps.filter(swap => swap.blockHash === filter.blockHash);
    }
  }
  throw new Error('Outside captured fixture');
}

http.createServer(async (request, response) => {
  let text = '';
  for await (const chunk of request) text += chunk;
  const reply = {jsonrpc: '2.0', id: null};
  try {
    const {id, method, params} = JSON.parse(text);
    reply.id = id;
    reply.result = replay(method, params);
  } catch (error) {
    reply.error = {code: -32602, message: error.message};
  }
  response.writeHead(200, {'Content-Type': 'application/json'});
  response.end(JSON.stringify(reply));
}).listen(Number(process.env.REPLAY_PORT || 18646), '127.0.0.1');
