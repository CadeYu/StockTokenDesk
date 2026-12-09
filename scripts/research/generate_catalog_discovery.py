#!/usr/bin/env python3
"""Project the frozen RHJ discovery snapshot into a catalog detail lookup."""

import argparse
import hashlib
import json
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / 'docs/project/snapshots/2026-12-07-rhj-uniswap-pool-discovery.json'
SOURCE_SHA256 = '48399cf769e129e5217bfe8ca273534c2e7aadf4ae84a88f85ce24813137b4e0'
OUTPUT = ROOT / 'backend/src/main/resources/static/historical-pools.json'


def render():
    raw = SOURCE.read_bytes()
    if hashlib.sha256(raw).hexdigest() != SOURCE_SHA256:
        raise ValueError('Frozen discovery snapshot checksum mismatch')
    snapshot = json.loads(raw)
    cutoff = snapshot['cutoff']
    tokens = {
        row['contractAddress'].lower(): {
            'uid': row['rhjUid'].lower(), **row['poolCounts']
        }
        for row in snapshot['records']
    }
    if len(tokens) != snapshot['counts']['targetRecords']:
        raise ValueError('Missing or duplicate token identity')
    payload = {
        'chainId': snapshot['chainId'],
        'cutoffBlock': cutoff['cutoffBlock'],
        'cutoffTime': cutoff['cutoffBlockTimestamp'],
        'tokens': tokens,
    }
    return (json.dumps(payload, separators=(',', ':')) + '\n').encode('ascii')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true', help='Check the committed projection')
    args = parser.parse_args()
    data = render()
    if args.check:
        if not OUTPUT.is_file() or OUTPUT.read_bytes() != data:
            parser.exit(1, 'Static historical discovery lookup is missing or stale\n')
    else:
        OUTPUT.write_bytes(data)


if __name__ == '__main__':
    main()
