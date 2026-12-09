#!/usr/bin/env python3
"""Rebuild the RHJ pool-discovery summary from frozen read-only evidence."""

import argparse
import gzip
import hashlib
import json
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SNAPSHOTS = ROOT / 'docs/project/snapshots'
GROUPS = ('presentInBoth', 'rhjDirectoryOnly')


def require(condition, message):
    if not condition:
        raise ValueError(message)


def sha256(path):
    with path.open('rb') as source:
        return hashlib.file_digest(source, 'sha256').hexdigest()


def address(word):
    require(len(word) == 66 and word.startswith('0x'), 'Invalid address word')
    require(int(word[2:26], 16) == 0, 'Nonzero address padding')
    return '0x' + word[-40:].lower()


def decode_event(protocol, log, config):
    require(log['address'].lower() == config['address'].lower(), 'Emitter mismatch')
    topics = log['topics']
    require(len(topics) == 4 and topics[0] == config['eventTopic'], 'Topic mismatch')
    require(log.get('removed') is False, 'Removed or unqualified log')
    height = int(log['blockNumber'], 16)
    require(config['fromBlock'] <= height <= config['toBlock'], 'Out-of-range event')
    for field in ('blockHash', 'transactionHash'):
        require(len(log[field]) == 66, 'Missing event provenance')
    words = ['0x' + log['data'][i:i + 64] for i in range(2, len(log['data']), 64)]
    indexes = (1, 2) if protocol == 'v3' else (2, 3)
    first, second = (address(topics[i]) for i in indexes)
    require(int(first, 16) < int(second, 16), 'Invalid currency order')
    require(len(words) == (2 if protocol == 'v3' else 5), 'Invalid event payload')
    spacing_word = words[0 if protocol == 'v3' else 1]
    spacing = int(spacing_word, 16)
    if spacing >= 1 << 255:
        spacing -= 1 << 256
    require(0 < spacing < 32768, 'Invalid tick spacing')
    pool = {
        'protocol': protocol,
        'currency0': first,
        'currency1': second,
        'feeRaw': int(topics[3] if protocol == 'v3' else words[0], 16),
        'tickSpacing': spacing,
        'blockNumber': height,
        'blockHash': log['blockHash'],
        'transactionHash': log['transactionHash'],
        'logIndex': int(log['logIndex'], 16),
    }
    if protocol == 'v3':
        pool['poolAddress'] = address(words[1])
    else:
        pool['poolId'] = topics[1]
        pool['hooks'] = address(words[2])
        pool['dynamicFeeFlag'] = bool(pool['feeRaw'] == 0x800000)
    return pool


def validate_coverage(manifest):
    require(manifest['chainId'] == 4663, 'Unexpected chain')
    require(manifest['unresolvedRangeCount'] == 0, 'Unresolved scan ranges')
    for protocol, config in manifest['protocols'].items():
        rows = sorted((r for r in manifest['ranges'] if r['proto'] == protocol),
                      key=lambda r: r['from'])
        cursor = config['fromBlock']
        count = 0
        for row in rows:
            require(row['status'] == 'ok', 'Failed leaf range')
            require(row['from'] == cursor and row['to'] >= cursor,
                    'Gap or overlap in scan ranges')
            require(len(row['logsSha256']) == 64, 'Missing response digest')
            cursor = row['to'] + 1
            count += row['logCount']
        require(cursor == config['toBlock'] + 1 == manifest['cutoffBlock'] + 1,
                'Incomplete requested block coverage')
        require(count == config['returnedEventCount'], 'Returned event count drift')
        require(len(rows) == config['successfulRangeCount'], 'Range count drift')


def validate_rpc_evidence(manifest, evidence):
    checks = json.loads((evidence / 'rpc-checks.json').read_text())['checks']
    by_label = {check['label']: check for check in checks}
    require(by_label['primary-chain-id']['response']['result'] == '0x1237',
            'RPC chain mismatch')
    block = by_label['cutoff-block']['response']['result']
    require(block['hash'] == manifest['cutoffBlockHash']
            and int(block['number'], 16) == manifest['cutoffBlock'], 'Cutoff drift')
    official = json.loads((evidence / 'official-deployments.json').read_text())
    for protocol, config in manifest['protocols'].items():
        contract = 'UniswapV3Factory' if protocol == 'v3' else 'PoolManager'
        matches = [r for r in official['data']['records']
                   if r.get('chainId') == 4663 and r.get('contract') == contract]
        require(len(matches) == 1 and matches[0]['address'].lower() == config['address'],
                'Official deployment mismatch')
        name = 'v3-factory' if protocol == 'v3' else 'v4-manager'
        before = by_label[name + '-code-before']['response']['result']
        deployed = by_label[name + '-code-deployment']['response']['result']
        cutoff = by_label[name + '-code-cutoff']['response']['result']
        require(before == '0x' and deployed == cutoff and len(cutoff) > 2,
                'Historical code evidence mismatch')
        runtime = bytes.fromhex(cutoff[2:])
        require(len(runtime) == config['runtimeCodeBytes']
                and hashlib.sha256(runtime).hexdigest() == config['runtimeCodeSha256'],
                'Runtime code digest drift')
        receipt = by_label[name + '-deployment-receipt']['response']['result']
        require(receipt['status'] == '0x1'
                and receipt['transactionHash'] == config['associatedDeploymentTransaction']
                and int(receipt['blockNumber'], 16) == config['fromBlock'],
                'Associated deployment receipt mismatch')
    repair = by_label['v3-final-gap-repair']['response']['result']
    repair_range = next(r for r in manifest['ranges'] if 'repairEvidenceLabel' in r)
    digest = hashlib.sha256(b''.join(
        (json.dumps(log, sort_keys=True, separators=(',', ':')) + '\n').encode()
        for log in repair)).hexdigest()
    require(len(repair) == repair_range['logCount']
            and digest == repair_range['logsSha256'], 'Repair evidence drift')


def build(catalog_path, evidence):
    manifest = json.loads((evidence / 'coverage.json').read_text())
    validate_coverage(manifest)
    validate_rpc_evidence(manifest, evidence)
    require(sha256(evidence / manifest['historicalScannerSource'])
            == manifest['historicalScannerSourceSha256'], 'Historical scanner drift')
    require(sha256(catalog_path) == manifest['sourceCatalogSha256'], 'Catalog drift')
    events_path = evidence / manifest['targetEvents']['path']
    require(sha256(events_path) == manifest['targetEvents']['sha256'], 'Event archive drift')
    catalog = json.loads(catalog_path.read_text())
    assets = {}
    for group in GROUPS:
        for asset in catalog['sets'][group]:
            key = asset['contractAddress'].lower()
            require(key not in assets and asset['chainId'] == 4663, 'Duplicate token')
            assets[key] = {'group': group, **asset}
    records = {key: {
        'group': value['group'], 'contractAddress': value['contractAddress'],
        'rhjUid': value['rhjUid'], 'ticker': value['ticker'],
        'tokenName': value['tokenName'], 'poolCounts': {'v3': 0, 'v4': 0},
        'firstCreationBlock': None, 'lastCreationBlock': None, 'examples': {},
    } for key, value in assets.items()}
    event_ids, pool_ids = set(), set()
    protocol_counts, hooks, event_counts = Counter(), Counter(), Counter()
    group_pools = {group: {'v3': set(), 'v4': set()} for group in GROUPS}
    dynamic = 0
    with gzip.open(events_path, 'rt') as source:
        for line in source:
            event = json.loads(line)
            protocol, log = event['protocol'], event['log']
            pool = decode_event(protocol, log, manifest['protocols'][protocol])
            event_id = (protocol, log['blockHash'], log['transactionHash'], log['logIndex'])
            pool_id = (protocol, pool.get('poolAddress', pool.get('poolId')))
            require(event_id not in event_ids, 'Duplicate event')
            require(pool_id not in pool_ids, 'Duplicate pool identity')
            matched = [a for a in (pool['currency0'], pool['currency1']) if a in assets]
            require(matched, 'Unrelated event in target archive')
            event_ids.add(event_id)
            pool_ids.add(pool_id)
            protocol_counts[protocol] += 1
            event_counts[protocol] += 1
            if protocol == 'v4':
                hooks[pool['hooks']] += 1
                dynamic += pool['dynamicFeeFlag']
            for key in matched:
                record = records[key]
                record['poolCounts'][protocol] += 1
                group_pools[record['group']][protocol].add(pool_id)
                height = pool['blockNumber']
                first, last = record['firstCreationBlock'], record['lastCreationBlock']
                record['firstCreationBlock'] = height if first is None else min(first, height)
                record['lastCreationBlock'] = height if last is None else max(last, height)
                record['examples'].setdefault(protocol, pool)
    require(dict(event_counts) == manifest['targetEvents']['matchingEventCounts'],
            'Target event counts differ from manifest')
    output_records = sorted(records.values(), key=lambda r: (r['group'], r['ticker']))
    groups = {}
    for group in GROUPS:
        rows = [r for r in output_records if r['group'] == group]
        groups[group] = {
            'targetRecords': len(rows),
            'withV3PoolEvent': sum(r['poolCounts']['v3'] > 0 for r in rows),
            'withV4PoolEvent': sum(r['poolCounts']['v4'] > 0 for r in rows),
            'withoutPoolEvent': sum(not any(r['poolCounts'].values()) for r in rows),
            'uniquePoolsByProtocol': {p: len(v) for p, v in group_pools[group].items()},
        }
    checks = json.loads((evidence / 'rpc-checks.json').read_text())['checks']
    generated = max(check['completedAt'] for check in checks)
    return {
        'schemaVersion': 2, 'artifactGeneratedFromEvidenceThrough': generated,
        'snapshotDate': '2026-12-07', 'chainId': 4663,
        'purpose': 'Internal research only. Pool creation discovery without liquidity or quote validation.',
        'cutoff': {k: manifest[k] for k in
                   ('cutoffBlock', 'cutoffBlockHash', 'cutoffBlockTimestamp', 'coverageStatus')},
        'rpcEndpoint': manifest['endpoint'], 'protocols': manifest['protocols'],
        'counts': {
            'targetRecords': len(assets), 'uniquePoolsByProtocol': dict(protocol_counts),
            'uniquePoolsTotal': len(pool_ids),
            'poolReferences': sum(sum(r['poolCounts'].values()) for r in output_records),
            'byGroup': groups,
            'v4WithDynamicFeeFlag': dynamic,
            'v4WithNonzeroHook': sum(v for hook, v in hooks.items() if int(hook, 16)),
            'v4MostObservedHooks': [{'address': k, 'poolCount': v}
                                    for k, v in hooks.most_common(5)],
        },
        'evidence': [
            {'path': str(p.relative_to(SNAPSHOTS)), 'sha256': sha256(p)}
            for p in [catalog_path, evidence / 'coverage.json', events_path,
                      evidence / 'rpc-checks.json', evidence / 'official-deployments.json',
                      evidence / 'scanner-used.py.txt']
        ],
        'records': output_records,
        'limitations': [
            'Successful requested ranges are not proof of provider completeness or finalized history.',
            'Only the two recorded emitters and PoolCreated/Initialize signatures are covered.',
            'Unique pool identities differ from per-token pool references for target-to-target pairs.',
            'No pool liquidity, route, executable quote, router, or hook safety validation was performed.',
            'Dynamic fee is a flag; feeRaw 8388608 is not a static fee percentage.',
            'Historical code samples do not establish full archive-state access or a production SLA.',
            'Production data access, display, persistence, derivation, and redistribution rights remain unconfirmed.',
        ],
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--catalog', type=Path, default=SNAPSHOTS /
                        '2026-12-07-rhj-uniswap-stocks-address-reconciliation.json')
    parser.add_argument('--evidence', type=Path, default=SNAPSHOTS / '2026-12-07-pool-evidence')
    parser.add_argument('--output', type=Path, default=SNAPSHOTS /
                        '2026-12-07-rhj-uniswap-pool-discovery.json')
    parser.add_argument('--check', action='store_true', help='Verify without writing the summary')
    args = parser.parse_args()
    result = build(args.catalog.resolve(), args.evidence.resolve())
    if args.check:
        require(result == json.loads(args.output.read_text()), 'Summary differs from evidence')
    else:
        args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps(result['counts'], indent=2))


if __name__ == '__main__':
    main()
