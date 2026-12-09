"""Capture canonical headers and Uniswap v3 Swap logs around a curated SEC filing."""
import argparse
import gzip
import json
import os
import tempfile
import time
import subprocess
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RESOURCES = ROOT / 'backend/src/main/resources'
SWAP = '0xc42079f94a6350d7e6235f29174924f928cc2ac818eb64fed8004e115fbcca67'
WINDOW_SECONDS = 300
BATCH_SIZE = 10


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('accession')
    parser.add_argument('pool')
    parser.add_argument('output', type=Path)
    parser.add_argument('--cache', type=Path, help='Directory for resumable header batches')
    parser.add_argument('--bounds', nargs=2, type=int, metavar=('FIRST', 'LAST'))
    args = parser.parse_args()
    pool = args.pool.lower()
    endpoint = os.environ['ROBINHOOD_RPC_URL']

    def batch(calls):
        payload = [dict(jsonrpc='2.0', id=i, method=m, params=p) for i, (m, p) in enumerate(calls)]
        response = subprocess.run(['curl', '--fail', '--silent', '--show-error', '--max-time', '30',
                                   '--retry', '2', '--retry-max-time', '60', '-H', 'Content-Type: application/json',
                                   '--data-binary', '@-', endpoint], input=json.dumps(payload), text=True,
                                  stdout=subprocess.PIPE, check=True)
        rows = json.loads(response.stdout)
        if not isinstance(rows, list) or len(rows) != len(calls):
            raise ValueError('Incomplete RPC batch')
        rows.sort(key=lambda row: row['id'])
        if any(row['id'] != i or row.get('result') is None for i, row in enumerate(rows)):
            raise ValueError('Missing RPC result: ' + str([row.get('error') for row in rows if row.get('result') is None]))
        return [row['result'] for row in rows]

    def header(height):
        return batch([('eth_getBlockByNumber', [hex(height), False])])[0]

    issuers = json.loads((RESOURCES / 'events/sec-quarterly-filings.json').read_text())
    [(issuer, filing)] = [(i, f) for i in issuers for f in i['filings'] if f['accession'] == args.accession]
    routes = json.loads((RESOURCES / 'trading/verified-routes.json').read_text())
    if not any(r['chainId'] == issuer['chainId'] and r['protocol'] == 'v3' and r['poolId'] == pool
               and r['stock']['address'] == issuer['address'] for r in routes):
        raise ValueError('Pool does not match filing token')
    chain, tip = batch([('eth_chainId', []), ('eth_blockNumber', [])])
    tip = int(tip, 16)
    if int(chain, 16) != issuer['chainId']:
        raise ValueError('Wrong chain')
    anchor = int(datetime.fromisoformat(filing['acceptedAt']).timestamp())

    def lower_bound(second, low=0):
        high = tip + 1
        while low < high:
            mid = (low + high) // 2
            if int(header(mid)['timestamp'], 16) < second:
                low = mid + 1
            else:
                high = mid
        return low

    if args.bounds:
        first, last = args.bounds
    else:
        first = lower_bound(anchor - WINDOW_SECONDS) - 1
        last = lower_bound(anchor + WINDOW_SECONDS, first + 1)
    if first < 0 or last > tip or last - first > 20002:
        raise ValueError('Window lacks bounded historical anchors')
    print(f'Capturing heights {first}..{last}', flush=True)
    if args.cache:
        args.cache.mkdir(parents=True, exist_ok=True)
    headers = []
    for start in range(first, last + 1, BATCH_SIZE):
        heights = range(start, min(last + 1, start + BATCH_SIZE))
        cache = args.cache / f'{chain}-{start}-{heights[-1]}.json' if args.cache else None
        if cache and cache.exists():
            blocks = json.loads(cache.read_text())
        else:
            blocks = batch([('eth_getBlockByNumber', [hex(h), False]) for h in heights])
            blocks = [{k: b[k] for k in ('number', 'hash', 'parentHash', 'timestamp')} for b in blocks]
            if cache:
                with tempfile.NamedTemporaryFile(mode='w', dir=cache.parent, delete=False) as tmp:
                    json.dump(blocks, tmp)
                os.replace(tmp.name, cache)
            time.sleep(0.6)
        if len(blocks) != len(heights):
            raise ValueError('Incomplete cached batch')
        for h, block in zip(heights, blocks):
            if int(block['number'], 16) != h or (headers and (block['parentHash'] != headers[-1]['hash']
                    or int(block['timestamp'], 16) < int(headers[-1]['timestamp'], 16))):
                raise ValueError('Discontinuous headers')
            headers.append({k: block[k] for k in ('number', 'hash', 'parentHash', 'timestamp')})
    seconds = [int(h['timestamp'], 16) for h in headers]
    if not (seconds[0] < anchor - WINDOW_SECONDS <= seconds[1]
            and seconds[-2] < anchor + WINDOW_SECONDS <= seconds[-1]):
        raise ValueError('Capture does not bracket filing windows')
    swaps = []
    for start in range(first, last + 1, 1000):
        stop = min(last, start + 999)
        [logs] = batch([('eth_getLogs', [dict(address=pool, topics=[SWAP], fromBlock=hex(start), toBlock=hex(stop))])])
        for log in logs:
            height = int(log['blockNumber'], 16)
            if not (start <= height <= stop and log['blockHash'] == headers[height-first]['hash']
                    and log['address'].lower() == pool and log['topics'][0] == SWAP and not log.get('removed')):
                raise ValueError('Log does not match canonical pool history')
        swaps.extend(logs)
    if header(last)['hash'] != headers[-1]['hash'] or len({(s['blockHash'], s['logIndex']) for s in swaps}) != len(swaps):
        raise ValueError('Changed chain or duplicate logs')
    data = dict(chainId=int(chain, 16), pool=pool, accession=args.accession, headers=headers, swaps=swaps)
    with tempfile.NamedTemporaryFile(dir=args.output.parent, delete=False) as output:
        output.write(gzip.compress(json.dumps(data, separators=(',', ':')).encode(), mtime=0))
    os.replace(output.name, args.output)
    print(f'Saved {len(headers)} headers and {len(swaps)} swaps')


if __name__ == '__main__':
    main()
