#!/usr/bin/env python3
"""Project every frozen RHJ/USDG creation event into the Java route inventory."""

import argparse
import gzip
import hashlib
import json
import re
from datetime import datetime, timedelta, timezone
from pathlib import Path

from rebuild_pool_discovery import GROUPS, SNAPSHOTS, decode_event, require, validate_coverage

TRADING = Path(__file__).resolve().parents[2] / 'backend/src/main/resources/trading'
EVIDENCE = SNAPSHOTS / '2026-12-07-pool-evidence'
USDG = '0x5fc5360d0400a0fd4f2af552add042d716f1d168'
OUTPUT = TRADING / 'rhj-usdg-pools.json.gz'
DEFAULT_DELTA = SNAPSHOTS / 'usdg-creation-delta.json.gz'


def checked_file(path, digest):
    require(hashlib.sha256(path.read_bytes()).hexdigest() == digest, f'Evidence drift: {path}')
    return path


def read_delta(path, metadata):
    with (gzip.open(path, 'rt') if path.suffix == '.gz' else path.open()) as source:
        delta = json.load(source)
    require(delta.get('chainId', 4663) == 4663, 'Wrong delta chain')
    require(delta.get('baseBlockHash', metadata['cutoffBlockHash']) == metadata['cutoffBlockHash'], 'Wrong base hash')
    base, end = delta['baseBlock'], delta['endBlock']
    require(type(base) is int and base == metadata['cutoffBlock'], 'Delta does not follow frozen cutoff')
    require(type(end) is int and end > base, 'Invalid delta end block')
    require(re.fullmatch('0x[0-9a-f]{64}', delta['endBlockHash']), 'Invalid delta end hash')
    if type(delta['endTime']) is int:
        delta['endTime'] = datetime.fromtimestamp(delta['endTime'], timezone.utc).isoformat()
    timestamp = datetime.fromisoformat(delta['endTime'].replace('Z', '+00:00'))
    require(timestamp.utcoffset() == timedelta(0) and timestamp >= datetime.fromisoformat(metadata['cutoffTime']),
            'Invalid delta end time')
    require(isinstance(delta['events'], list), 'Invalid delta events')
    return delta


def render(evidence, delta_path=None):
    manifest = json.loads((evidence / 'coverage.json').read_text())
    validate_coverage(manifest)
    catalog = json.loads(checked_file(evidence / manifest['sourceCatalog'],
                                      manifest['sourceCatalogSha256']).read_text())
    official = {r['contractAddress'].lower() for group in GROUPS for r in catalog['sets'][group]}
    metadata, preferred = {}, {}
    for name in ('verified-routes', 'catalog-v3-previews', 'catalog-v4-previews'):
        for row in json.loads((TRADING / (name + '.json')).read_text()):
            asset = row['stock']
            require(metadata.setdefault(asset['address'], asset) == asset, 'Asset metadata conflict')
            preferred.setdefault(row['poolId'], row)
    events = manifest['targetEvents']
    archive = checked_file(evidence / events['path'], events['sha256'])
    rows = {}

    def collect(event, config):
        protocol = event['protocol']
        pool = decode_event(protocol, event['log'], config)
        pair = {pool['currency0'], pool['currency1']}
        if USDG not in pair:
            return False
        stock, = pair - {USDG}
        if stock not in official:
            return False
        identity = pool.get('poolAddress') or pool['poolId']
        require(identity not in rows, f'Duplicate pool: {identity}')
        row = dict(chainId=manifest['chainId'], protocol=protocol, poolId=identity,
                   stock=metadata[stock], settlement=dict(address=USDG, symbol='USDG', decimals=6),
                   feePips=pool['feeRaw'])
        if protocol == 'v4':
            row.update(tickSpacing=pool['tickSpacing'], hooks=pool['hooks'])
        rows[identity] = row
        return True

    with gzip.open(archive, 'rt') as source:
        for line in source:
            event = json.loads(line)
            collect(event, manifest['protocols'][event['protocol']])
    cutoff = dict(cutoffBlock=manifest['cutoffBlock'], cutoffBlockHash=manifest['cutoffBlockHash'],
                  cutoffTime=manifest['cutoffBlockTimestamp'])
    if delta_path:
        delta = read_delta(delta_path, cutoff)
        blocks, positions = {}, set()
        for event in delta['events']:
            log = event['log']
            height = int(log['blockNumber'], 16)
            position = (height, int(log['logIndex'], 16))
            require(position not in positions, 'Duplicate delta log')
            positions.add(position)
            require(blocks.setdefault(height, log['blockHash']) == log['blockHash'], 'Conflicting delta blocks')
            config = dict(manifest['protocols'][event['protocol']],
                          fromBlock=delta['baseBlock'] + 1, toBlock=delta['endBlock'])
            require(collect(event, config), 'Delta event outside RHJ/USDG scope')
        require(blocks.get(delta['endBlock'], delta['endBlockHash']) == delta['endBlockHash'], 'End hash mismatch')
        cutoff = dict(cutoffBlock=delta['endBlock'], cutoffBlockHash=delta['endBlockHash'], cutoffTime=delta['endTime'])
    for identity, prior in preferred.items():
        require(rows.get(identity) == prior, f'Prior route absent or inconsistent: {identity}')
    # Preserve the reviewed and preview defaults before listing the other discovered pools.
    ordered = [rows[key] for key in [*preferred, *sorted(rows.keys() - preferred.keys())]]
    return (json.dumps(dict(metadata=cutoff, routes=ordered), separators=(',', ':')) + '\n').encode('ascii')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--evidence', type=Path, default=EVIDENCE)
    inputs = parser.add_mutually_exclusive_group()
    inputs.add_argument('--delta', type=Path, default=DEFAULT_DELTA if DEFAULT_DELTA.exists() else None,
                        help='Contiguous USDG creation capture (defaults to the archived delta when present)')
    inputs.add_argument('--frozen-only', action='store_true', help='Do not apply any delta')
    parser.add_argument('--output', type=Path, default=OUTPUT)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    data = render(args.evidence, None if args.frozen_only else args.delta)
    if args.check:
        require(gzip.decompress(args.output.read_bytes()) == data, 'Inventory differs from evidence')
    else:
        with args.output.open('wb') as dest, gzip.GzipFile(filename='', fileobj=dest, mode='wb', mtime=0) as out:
            out.write(data)


if __name__ == '__main__':
    main()
