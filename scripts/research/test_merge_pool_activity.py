import unittest
from copy import deepcopy

from merge_pool_activity import merge


class MergeTest(unittest.TestCase):
    def setUp(self):
        source = dict(archiveSha256='archive', catalogSha256='catalog', inventoryEndBlock=100,
                      inventoryEndBlockHash='inventory', inventoryPoolCount=2, firstBlock=1, lastBlock=90,
                      endBoundaryBlock=91, endBoundaryHash='end', failedRanges=[dict(firstBlock=65, lastBlock=70)])
        self.base = dict(chainId=4663, bucketSeconds=3600, endTime='1970-01-08T00:00:00Z',
                         coverage=[False] * 167 + [True], pools=[], source=source)
        self.patch = deepcopy(self.base)
        self.patch['endTime'] = '1970-01-07T23:00:00Z'
        self.patch['source'].update(firstBlock=50, lastBlock=75, endBoundaryBlock=76,
                                    endBoundaryHash='prior', failedRanges=[])
        self.patch['pools'] = [dict(poolId='pool', token='token', swapCount=[0] * 167 + [3],
                                    volumeRaw=['0'] * 167 + ['9007199254740993'])]

    def test_keeps_anchor_and_shifts_only_completed_hours(self):
        result = merge(self.base, self.patch)
        self.assertEqual(result['coverage'], [False] * 166 + [True, True])
        self.assertEqual(result['pools'][0]['volumeRaw'][-2:], ['9007199254740993', '0'])
        self.assertEqual(result['pools'][0]['swapCount'][-2:], [3, 0])
        self.assertEqual(result['source']['endBoundaryHash'], 'end')
        self.assertEqual(result['source']['failedRanges'], [])
        self.assertEqual(result['source']['repairs'][0]['resolvedRanges'], self.base['source']['failedRanges'])
        self.assertEqual(sum(self.base['coverage']), 1)

    def test_rejects_disagreeing_overlap_even_if_base_omits_row(self):
        self.base['coverage'][-2] = self.patch['coverage'][-2] = True
        with self.assertRaisesRegex(ValueError, 'Overlapping evidence differs'):
            merge(self.base, self.patch)

    def test_partial_repair_preserves_rpc_failure_provenance(self):
        self.patch['source']['failedRanges'] = [dict(firstBlock=50, lastBlock=51)]
        result = merge(self.base, self.patch)
        self.assertEqual(sum(result['coverage']), 2)
        self.assertEqual(result['source']['failedRanges'], self.base['source']['failedRanges'])
        self.assertEqual(result['source']['repairs'][0]['source']['failedRanges'],
                         self.patch['source']['failedRanges'])

    def test_rejects_different_inventory(self):
        self.patch['source']['inventoryEndBlockHash'] = 'changed'
        with self.assertRaisesRegex(ValueError, 'Different inventory'):
            merge(self.base, self.patch)


if __name__ == '__main__':
    unittest.main()
