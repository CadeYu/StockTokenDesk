#!/usr/bin/env python3
"""Fill missing hourly buckets from an independently completed, same-inventory capture."""
import argparse
import gzip
import json
from datetime import datetime
from pathlib import Path

from capture_pool_activity import HOUR, HOURS, require, write_snapshot


def timestamp(value):
    return int(datetime.fromisoformat(value.replace('Z', '+00:00')).timestamp())


def merge(base, patch):
    old, new = base['source'], patch['source']
    for key in ('archiveSha256', 'catalogSha256', 'deltaSha256', 'inventoryEndBlock',
                'inventoryEndBlockHash', 'inventoryPoolCount'):
        require(old.get(key) == new.get(key), 'Different inventory: ' + key)
    require(base['chainId'] == patch['chainId'] == 4663 and base['bucketSeconds'] == patch['bucketSeconds'] == HOUR,
            'Different chain or bucket size')
    require(old['firstBlock'] <= new['firstBlock'] <= new['lastBlock'] <= old['lastBlock'],
            'Repair outside scanned blocks')
    require(new['endBoundaryBlock'] <= old['endBoundaryBlock'] <= old['inventoryEndBlock'],
            'Window anchor outside frozen inventory')
    if old['endBoundaryBlock'] == new['endBoundaryBlock']:
        require(old['endBoundaryHash'] == new['endBoundaryHash'], 'Conflicting window anchors')
    base_end, patch_end = timestamp(base['endTime']), timestamp(patch['endTime'])
    require(base_end % HOUR == patch_end % HOUR == 0 and patch_end <= base_end, 'Misaligned windows')
    offset = (base_end - patch_end) // HOUR
    coverage = base['coverage'].copy()
    require(len(coverage) == len(patch['coverage']) == HOURS, 'Incomplete coverage vectors')
    pairs = [(j - offset, j) for j, ok in enumerate(patch['coverage']) if ok]
    require(all(0 <= i < HOURS for i, _ in pairs), 'Repair outside base window')
    filled = [i for i, _ in pairs if not coverage[i]]
    require(filled, 'No new complete hours')
    by_pool = [{row['poolId']: row for row in snap['pools']} for snap in (base, patch)]
    rows = []
    for pool in sorted(by_pool[0].keys() | by_pool[1].keys()):
        prev, supplement = (index.get(pool) for index in by_pool)
        if prev and supplement:
            require(prev['token'] == supplement['token'], 'Pool token mismatch')
        counts = prev['swapCount'].copy() if prev else [0] * HOURS
        raw = prev['volumeRaw'].copy() if prev else ['0'] * HOURS
        for i, j in pairs:
            new_values = (supplement['swapCount'][j], supplement['volumeRaw'][j]) if supplement else (0, '0')
            if coverage[i]:
                require((counts[i], raw[i]) == new_values, 'Overlapping evidence differs')
            counts[i], raw[i] = new_values
        if any(counts):
            rows.append(dict(poolId=pool, token=(prev or supplement)['token'], swapCount=counts, volumeRaw=raw))
    for i in filled:
        coverage[i] = True
    repaired, pending = [], []
    for gap in old['failedRanges']:
        (repaired if not new['failedRanges'] and new['firstBlock'] <= gap['firstBlock'] <= gap['lastBlock'] <= new['lastBlock']
         else pending).append(gap)
    provenance = dict(old, failedRanges=pending, repairs=[*old.get('repairs', []),
                      dict(endTime=patch['endTime'], filledBuckets=filled, resolvedRanges=repaired, source=new)])
    return dict(base, coverage=coverage, pools=rows, source=provenance)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('base', type=Path)
    parser.add_argument('repair', type=Path)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    with gzip.open(args.base) as base, gzip.open(args.repair) as repair:
        result = merge(json.load(base), json.load(repair))
    write_snapshot(args.output, result)
    print(f"Saved {sum(result['coverage'])}/{HOURS} complete hours to {args.output}")


if __name__ == '__main__':
    main()
