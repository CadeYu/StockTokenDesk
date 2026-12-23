import gzip
import json
import unittest
from argparse import Namespace
from unittest.mock import patch

import capture_pool_activity as activity


class SwapTest(unittest.TestCase):
    def test_recorded_v3_swap_and_duplicate(self):
        path = activity.ROOT / 'backend/src/test/resources/market/rblx-usdg-v3-receipt.json'
        receipt = json.loads(path.read_bytes())
        log, = [row for row in receipt['receipt']['logs'] if row['logIndex'] == receipt['logIndex']]
        pools = {receipt['pool']: (receipt['tokens'][1]['address'], 0)}
        height = int(log['blockNumber'], 16)
        timestamp = int(log['blockTimestamp'], 16)
        def block_hour(_):
            return timestamp // 3600

        result = activity.aggregate([log, log], 'v3', pools, None, height, height, block_hour)
        self.assertEqual(result[receipt['pool'], timestamp // 3600], [abs(int(receipt['amount0'])), 1])
        with self.assertRaisesRegex(ValueError, 'timestamp contradicts'):
            activity.aggregate([log], 'v3', pools, None, height, height, lambda _: timestamp // 3600 + 1)
        with self.assertRaisesRegex(ValueError, 'Conflicting duplicate'):
            activity.aggregate([log, dict(log, transactionHash='conflict')], 'v3', pools,
                               None, height, height, block_hour)

    def test_v4_uses_second_side_and_sums_absolute_values(self):
        manager, pool = '0x' + '1' * 40, '0x' + '2' * 64
        magnitude = 9007199254740993
        logs = []
        for index, amount in enumerate([-magnitude, magnitude]):
            words = [46, amount, 3, 4, 5, 6]
            logs.append(dict(topics=[activity.TOPIC['v4'], pool, 'sender'], address=manager,
                             blockNumber='0x10', blockTimestamp='0x0', blockHash='hash', transactionHash='tx',
                             removed=False, logIndex=hex(index),
                             data='0x' + b''.join(w.to_bytes(32, 'big', signed=True) for w in words).hex()))
        def block_hour(_):
            return 2

        result = activity.aggregate(logs, 'v4', {pool: ('token', 1)}, manager, 16, 20, block_hour)
        self.assertEqual(result[pool, 2], [magnitude * 2, 2])
        with self.assertRaisesRegex(ValueError, 'Unexpected PoolManager'):
            activity.aggregate(logs, 'v4', {}, 'other', 16, 20, block_hour)
        with self.assertRaisesRegex(ValueError, 'Invalid Swap'):
            activity.aggregate([dict(logs[0], removed=True)], 'v4', {}, manager, 16, 20, block_hour)

    def test_boundary_returns_first_block_at_duplicate_timestamp(self):
        stamps = [12, 12, 18, 21, 21, 21, 28, 28, 33]
        for target in range(12, 34):
            expected = next(i for i, stamp in enumerate(stamps) if stamp >= target)
            self.assertEqual(activity.boundary(target, 0, 8, lambda i: (stamps[i], '')), expected)


class CaptureTest(unittest.TestCase):
    def capture(self, fail=None, **changes):
        pool, manager = '0x' + 'a' * 40, '0x' + 'b' * 40
        options = dict(evidence_dir=None, catalog=None, delta=None, rpc_url='unused', header_rpc_url=None, hours=3,
                       end_time='1970-01-01T03:00:00Z', from_block=None, to_block=None,
                       chunk_blocks=2, workers=2)
        options.update(changes)
        source = dict(baseBlock=0, baseBlockHash='0', inventoryEndBlock=6, inventoryEndBlockHash='6',
                      inventoryEndTime='1970-01-01T03:00:00Z')

        def rpc(_, method, params):
            if method == 'eth_chainId':
                return hex(4663)
            if method == 'eth_blockNumber':
                return hex(9)
            if method == 'eth_getBlockByNumber':
                n = int(params[0], 16)
                return dict(number=hex(n), timestamp=hex(n * 1800), hash=str(n))
            self.assertEqual(method, 'eth_getLogs')
            query, = params
            if query['address'] == manager and query['fromBlock'] == fail:
                raise ValueError('range unavailable')
            return []

        with patch.object(activity, 'inventory', return_value=({pool: ('token', 0)}, manager, source)), \
                patch.object(activity, 'rpc', rpc):
            return activity.capture(Namespace(**options))

    def test_failed_v4_range_marks_gap_across_inventory(self):
        snapshot = self.capture(fail='0x2')
        self.assertEqual(snapshot['coverage'], [False] * 165 + [True, False, True])
        self.assertEqual(snapshot['source']['failedRanges'][0]['protocol'], 'v4')
        self.assertEqual(snapshot['pools'], [])

    def test_partial_block_bounds_do_not_claim_complete_hours(self):
        result = self.capture(from_block=1, to_block=4)
        self.assertEqual(result['coverage'][-3:], [False, True, False])

    def test_no_complete_hour_cannot_replace_snapshot(self):
        with self.assertRaisesRegex(ValueError, 'No complete hours'):
            self.capture(from_block=1, to_block=1)

    def test_explicit_end_cannot_pass_inventory_checkpoint(self):
        with self.assertRaisesRegex(ValueError, 'inventory checkpoint'):
            self.capture(end_time='1970-01-01T04:00:00Z')

    def test_default_end_clamped_to_inventory_checkpoint(self):
        result = self.capture(end_time=None)
        self.assertEqual(result['endTime'], '1970-01-01T03:00:00Z')

    def test_mid_hour_end_rejected(self):
        with self.assertRaisesRegex(ValueError, 'hour boundary'):
            self.capture(end_time='1970-01-01T03:01:00Z')


class PublishedSnapshotTest(unittest.TestCase):
    def test_sparse_activity_matches_published_frozen_inventory(self):
        resources = activity.ROOT / 'backend/src/main/resources/trading'
        with gzip.open(resources / 'rhj-usdg-pools.json.gz') as source:
            inventory = json.load(source)
        with gzip.open(resources / 'pool-activity.json.gz') as source:
            snapshot = json.load(source)
        routes = {row['poolId']: row for row in inventory['routes']}
        meta, provenance = inventory['metadata'], snapshot['source']
        self.assertEqual(provenance['inventoryEndBlockHash'], meta['cutoffBlockHash'])
        self.assertEqual(provenance['inventoryEndBlock'], meta['cutoffBlock'])
        self.assertEqual(provenance['inventoryPoolCount'], len(routes))
        self.assertEqual(len(snapshot['coverage']), activity.HOURS)
        self.assertTrue(any(snapshot['coverage']))
        self.assertEqual(len(snapshot['pools']), len({p['poolId'] for p in snapshot['pools']}))
        for row in snapshot['pools']:
            self.assertEqual(row['token'], routes[row['poolId']]['stock']['address'])
            self.assertTrue(any(row['swapCount']))
            self.assertEqual(len(row['swapCount']), activity.HOURS)
            self.assertEqual(len(row['volumeRaw']), activity.HOURS)
            for ok, count, raw in zip(snapshot['coverage'], row['swapCount'], row['volumeRaw']):
                self.assertTrue(type(count) is int and count >= 0 and raw.isdecimal())
                self.assertTrue(ok or count == 0)
                self.assertTrue(count or raw == '0')


if __name__ == '__main__':
    unittest.main()
