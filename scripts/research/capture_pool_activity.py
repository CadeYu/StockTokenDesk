#!/usr/bin/env python3
"""Capture hourly RHJ/USDG Swap activity over a frozen pool inventory."""
import argparse
import bisect
import concurrent.futures
import functools
import gzip
import hashlib
import json
import os
import random
import subprocess
import tempfile
import time
from collections import Counter, defaultdict
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urlsplit

from rebuild_pool_discovery import GROUPS, ROOT, SNAPSHOTS, decode_event, require, validate_coverage

HOUR, HOURS = 3600, 168
USDG = '0x5fc5360d0400a0fd4f2af552add042d716f1d168'
TOPIC = {'v3': '0xc42079f94a6350d7e6235f29174924f928cc2ac818eb64fed8004e115fbcca67',
         'v4': '0x40e9cecb9f5f1f1c5b9c97dec2917b7ee92e57ba5563708daca94dd84ad7112f'}


def digest(path):
    h = hashlib.sha256()
    with path.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            h.update(chunk)
    return h.hexdigest()


def inventory(directory, catalog, delta_path):
    manifest = json.loads((directory / 'coverage.json').read_bytes())
    validate_coverage(manifest)
    archive = directory / manifest['targetEvents']['path']
    require(digest(archive) == manifest['targetEvents']['sha256'] and
            digest(catalog) == manifest['sourceCatalogSha256'], 'Inventory digest mismatch')
    groups = json.loads(catalog.read_bytes())['sets']
    tokens = {a['contractAddress'].lower() for g in GROUPS for a in groups[g] if a['chainId'] == 4663}
    cutoff = manifest['cutoffBlock']
    source = dict(scope='Frozen RHJ catalog and USDG creation inventory only',
                  catalogSha256=manifest['sourceCatalogSha256'], archiveSha256=manifest['targetEvents']['sha256'],
                  baseBlock=cutoff, baseBlockHash=manifest['cutoffBlockHash'],
                  inventoryEndBlock=cutoff, inventoryEndBlockHash=manifest['cutoffBlockHash'],
                  inventoryEndTime=manifest['cutoffBlockTimestamp'])
    pools = {}

    def add(event, start, end):
        proto = event['protocol']
        config = dict(manifest['protocols'][proto], fromBlock=start, toBlock=end)
        p = decode_event(proto, event['log'], config)
        pair = [p['currency0'], p['currency1']]
        if USDG not in pair or pair[1 - pair.index(USDG)] not in tokens:
            return
        pool_id = p.get('poolId', p.get('poolAddress')).lower()
        require(pool_id not in pools, 'Duplicate creation identity')
        pools[pool_id] = (pair[1 - pair.index(USDG)], pair.index(USDG))

    with gzip.open(archive, 'rt') as stream:
        for row in stream:
            event = json.loads(row)
            add(event, manifest['protocols'][event['protocol']]['fromBlock'], cutoff)
    if delta_path:
        with (gzip.open(delta_path, 'rt') if delta_path.suffix == '.gz' else delta_path.open()) as stream:
            delta = json.load(stream)
        require(delta.get('chainId', 4663) == 4663, 'Delta chain mismatch')
        require(delta['baseBlock'] == cutoff and delta['endBlock'] >= cutoff, 'Delta does not extend archive')
        for event in delta['events']:
            add(event, cutoff + 1, delta['endBlock'])
        source.update(deltaSha256=digest(delta_path), inventoryEndBlock=delta['endBlock'],
                      inventoryEndBlockHash=delta['endBlockHash'], inventoryEndTime=delta['endTime'])
    source['inventoryPoolCount'] = len(pools)
    return pools, manifest['protocols']['v4']['address'], source


def rpc(url, method, params):
    body = json.dumps(dict(jsonrpc='2.0', method=method, params=params, id=1)).encode()
    deadline = time.monotonic() + 75
    for attempt in range(3):
        timeout = min(45, deadline - time.monotonic())
        if timeout <= 0:
            raise ValueError(f'{method}: deadline exceeded')
        try:
            p = subprocess.run(['curl', '-sS', '--compressed', '--max-time', f'{timeout:.3f}', '-H',
                                'Content-Type: application/json', '--data-binary', '@-', url],
                               input=body, capture_output=True)
            if p.returncode:
                raise ValueError(f'{method}: curl exit {p.returncode}')
            row = json.loads(p.stdout)
            require(row.get('id') == 1 and row.get('result') is not None,
                    f"{method}: RPC error {row.get('error', {}).get('code')}")
            return row['result']
        except ValueError:
            if attempt == 2:
                raise
            time.sleep(min(max(0, deadline - time.monotonic()), (1 + random.random()) * 2 ** attempt))


def boundary(timestamp, low, high, header):
    """First block at or after timestamp, even when blocks share timestamps."""
    if header(low)[0] >= timestamp:
        return low
    require(header(high)[0] >= timestamp, 'Unbracketed upper time bound')
    while high - low > 1:
        a, b = header(low)[0], header(high)[0]
        probe = max(low + 1, min(high - 1, low + (timestamp - a) * (high - low) // (b - a)))
        if header(probe)[0] < timestamp:
            low = probe
        else:
            high = probe
    return high


def aggregate(logs, proto, pools, manager, first, last, block_hour):
    require(isinstance(logs, list), 'Missing log range')
    seen, totals = {}, defaultdict(lambda: [0, 0])
    for log in logs:
        topics = log['topics']
        require(log['removed'] is False and topics[0] == TOPIC[proto] and len(topics) == 3, 'Invalid Swap')
        address = log['address'].lower()
        if proto == 'v4':
            require(address == manager, 'Unexpected PoolManager')
        pool_id = address if proto == 'v3' else topics[1].lower()
        if pool_id not in pools:
            continue
        number = int(log['blockNumber'], 16)
        require(first <= number <= last, 'Swap outside requested blocks')
        data = bytes.fromhex(log['data'][2:])
        require(len(data) == (160 if proto == 'v3' else 192), 'Malformed Swap data')
        offset = pools[pool_id][1] * 32
        amount = int.from_bytes(data[offset:offset + 32], 'big', signed=True)
        if proto == 'v4':
            require(-(1 << 127) <= amount < (1 << 127), 'Invalid int128 padding')
        hour = block_hour(number)
        # Some RPCs return 0x0 even when the canonical header has a timestamp.
        reported = int(log.get('blockTimestamp') or '0x0', 16)
        require(reported == 0 or reported // HOUR == hour, 'Log timestamp contradicts block boundary')
        key = number, int(log['logIndex'], 16)
        identity = log['blockHash'], log['transactionHash'], pool_id, amount, hour
        if key in seen:
            require(seen[key] == identity, 'Conflicting duplicate Swap')
            continue
        seen[key] = identity
        bucket = totals[pool_id, hour]
        bucket[0] += abs(amount)
        bucket[1] += 1
    return totals


def iso(epoch):
    return datetime.fromtimestamp(epoch, timezone.utc).isoformat().replace('+00:00', 'Z')


def capture(args):
    pools, manager, source = inventory(args.evidence_dir, args.catalog, args.delta)
    call = functools.partial(rpc, args.rpc_url)
    headers = functools.partial(rpc, args.header_rpc_url) if args.header_rpc_url else call
    require(int(call('eth_chainId', []), 16) == 4663 and
            (headers is call or int(headers('eth_chainId', []), 16) == 4663), 'Wrong chain')
    source.update(logRpcHost=urlsplit(args.rpc_url).hostname,
                  headerRpcHost=urlsplit(args.header_rpc_url or args.rpc_url).hostname)

    @functools.lru_cache(maxsize=4096)
    def header(height):
        block = headers('eth_getBlockByNumber', [hex(height), False])
        require(int(block['number'], 16) == height, 'RPC returned wrong block')
        return int(block['timestamp'], 16), block['hash']

    checkpoint_time, checkpoint_hash = header(source['inventoryEndBlock'])
    require(checkpoint_hash == source['inventoryEndBlockHash'], 'Inventory checkpoint changed')
    require(header(source['baseBlock'])[1] == source['baseBlockHash'], 'Base checkpoint changed')
    inventory_time = datetime.fromisoformat(source['inventoryEndTime'].replace('Z', '+00:00'))
    require(inventory_time.utcoffset() is not None and inventory_time.timestamp() == checkpoint_time,
            'Inventory timestamp mismatch')
    tip = int(headers('eth_blockNumber', []), 16)
    end = min(header(tip)[0], checkpoint_time) // HOUR * HOUR
    if args.end_time:
        dt = datetime.fromisoformat(args.end_time.replace('Z', '+00:00'))
        require(dt.utcoffset() is not None and dt.microsecond == 0, 'Expected timezone-qualified timestamp')
        end = int(dt.timestamp())
    require(end % HOUR == 0 and end <= header(tip)[0], 'Expected completed UTC hour boundary')
    require(end <= checkpoint_time, 'End time exceeds inventory checkpoint')
    start = end - HOUR * args.hours
    lower = min(source['baseBlock'], tip)
    if header(lower)[0] >= start:
        lower = 0
    lo = boundary(start, lower, tip, header)
    upper = boundary(end, lo, tip, header)
    with concurrent.futures.ThreadPoolExecutor(min(args.workers, 6)) as workers:
        hour_starts = [lo, *workers.map(lambda t: boundary(t, lo, upper, header), range(start + HOUR, end, HOUR))]

    def block_hour(number):
        return start // HOUR + bisect.bisect_right(hour_starts, number) - 1

    first = max(lo, args.from_block if args.from_block is not None else lo)
    last = min(upper - 1, args.to_block if args.to_block is not None else upper - 1)
    require(first <= last, 'Empty scan interval')
    anchor = header(upper)[1]
    # Coverage is conservative when a manual bound cuts through an hour.
    complete_start = start if first == lo else header(first - 1)[0] + 1
    complete_end = end if last == upper - 1 else header(last + 1)[0]
    origin = end - HOURS * HOUR
    coverage = [complete_start <= t and t + HOUR <= complete_end for t in range(origin, end, HOUR)]
    source.update(firstBlock=first, lastBlock=last, endBoundaryBlock=upper, endBoundaryHash=anchor,
                  firstBlockTime=iso(header(first)[0]), lastBlockTime=iso(header(last)[0]), failedRanges=[])
    print(f'Scanning {len(pools)} pools, blocks {first}..{last}, end {iso(end)}', flush=True)
    v3 = sorted(k for k in pools if len(k) == 42)

    def scan(a, b, proto):
        query = dict(fromBlock=hex(a), toBlock=hex(b), topics=[TOPIC[proto]], address=v3 if proto == 'v3' else manager)
        return aggregate(call('eth_getLogs', [query]), proto, pools, manager, a, b, block_hour)

    sums = defaultdict(Counter)
    with concurrent.futures.ThreadPoolExecutor(args.workers) as workers:
        jobs = {}
        for b in range(last, first - 1, -args.chunk_blocks):
            a = max(first, b - args.chunk_blocks + 1)
            for proto in TOPIC:
                if proto != 'v3' or v3:
                    jobs[workers.submit(scan, a, b, proto)] = (a, b, proto)
        for n, job in enumerate(concurrent.futures.as_completed(jobs), 1):
            a, b, proto = jobs[job]
            try:
                totals = job.result()
            except (ValueError, KeyError, TypeError, IndexError) as exc:
                print(f'Gap {proto} blocks {a}..{b}: {exc}', flush=True)
                source['failedRanges'].append(dict(protocol=proto, firstBlock=a, lastBlock=b, reason=str(exc)))
                for t in range(block_hour(a), block_hour(b) + 1):
                    coverage[t - origin // HOUR] = False
                continue
            for (pool, hour), (volume, count) in totals.items():
                require(start <= hour * HOUR < end, 'Swap timestamp outside capture window')
                i = hour - origin // HOUR
                sums[pool][i] += volume
                sums[pool][i + HOURS] += count
            if n % 25 == 0:
                print(f'Completed {n}/{len(jobs)} requests', flush=True)
    header.cache_clear()
    require(header(upper)[1] == anchor, 'Chain changed during capture')
    if headers is not call:
        require(call('eth_getBlockByNumber', [hex(upper), False])['hash'] == anchor,
                'Log and header endpoints disagree on window anchor')
    require(any(coverage), 'No complete hours; existing snapshot preserved')
    rows = []
    for pool, (token, _) in sorted(pools.items()):
        values = sums.get(pool, {})
        if not any(ok and values.get(i + HOURS, 0) for i, ok in enumerate(coverage)):
            continue
        rows.append(dict(token=token, poolId=pool,
                         volumeRaw=[str(values.get(i, 0)) if ok else '0' for i, ok in enumerate(coverage)],
                         swapCount=[values.get(i + HOURS, 0) if ok else 0 for i, ok in enumerate(coverage)]))
    source['failedRanges'].sort(key=lambda r: (r['firstBlock'], r['protocol']))
    return dict(chainId=4663, endTime=iso(end), bucketSeconds=HOUR, coverage=coverage, pools=rows, source=source)


def write_snapshot(path, result):
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as temp:
        try:
            with gzip.GzipFile(fileobj=temp, filename='', mode='wb', mtime=0) as zipped:
                zipped.write(json.dumps(result, separators=(',', ':')).encode())
            temp.flush()
            os.replace(temp.name, path)
        finally:
            Path(temp.name).unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--rpc-url', default=os.environ.get('ROBINHOOD_RPC_URL', 'https://rpc.mainnet.chain.robinhood.com'))
    parser.add_argument('--header-rpc-url', help='Optional same-chain endpoint for canonical block headers')
    parser.add_argument('--evidence-dir', type=Path, default=SNAPSHOTS / '2026-12-07-pool-evidence')
    parser.add_argument('--catalog', type=Path, default=SNAPSHOTS / '2026-12-07-rhj-uniswap-stocks-address-reconciliation.json')
    delta = parser.add_mutually_exclusive_group()
    delta.add_argument('--delta', type=Path, default=SNAPSHOTS / 'usdg-creation-delta.json.gz')
    delta.add_argument('--base-only', action='store_const', const=None, dest='delta')
    parser.add_argument('--end-time')
    parser.add_argument('--hours', type=int, default=168)
    parser.add_argument('--from-block', type=int)
    parser.add_argument('--to-block', type=int)
    parser.add_argument('--chunk-blocks', type=int, default=5000)
    parser.add_argument('--workers', type=int, default=4)
    parser.add_argument('--output', type=Path, default=ROOT / 'backend/src/main/resources/trading/pool-activity.json.gz')
    args = parser.parse_args()
    require(1 <= args.hours <= HOURS and args.chunk_blocks > 0 and args.workers > 0, 'Invalid scan settings')
    result = capture(args)
    write_snapshot(args.output, result)
    print(f"Saved {sum(result['coverage'])}/168 complete hours to {args.output}", flush=True)


if __name__ == '__main__':
    main()
