import * as RequestFailure from './request-failure.mjs';

export async function receiptText(record) {
  const gas = record.gasCostWei === null ? 'unknown' : `${record.gasCostWei} wei`;
  const received = record.receivedRaw === null ? 'unknown' : `${record.receivedRaw} raw (${record.intent.outputToken})`;
  let index = 'unknown.';
  if (record.status === 'success' && record.intent.kind === 'swap' && record.intent.transaction.chainId === '0x1237' &&
      /^0x[0-9a-f]{40}$/i.test(record.intent.pool) && record.height != null) {
    const params = new URLSearchParams({height: record.height, blockHash: record.blockHash, transactionHash: record.hash});
    try {
      const response = await fetch(`/api/chains/4663/v3/pools/${record.intent.pool}/swap-index?${params}`, {cache: 'no-store', signal: AbortSignal.timeout(5000)});
      await RequestFailure.check(response);
      const {status} = await response.json();
      if (status === 'INDEXED') index = 'indexed.';
      if (status === 'AWAITING_INDEX') index = 'awaiting index.';
    } catch (error) {
      index = RequestFailure.describe(error, 'unknown.', 'Recheck the receipt later.');
    }
  }
  return `Receipt ${record.status}: ${record.hash}. Gas: ${gas}. Received: ${received}. Index status ${index}`;
}
