import type { RouteBook } from '../trade/quotes';

export type TapeWindow = '24h' | '7d';
type PoolSeries = { volume: bigint[]; swaps: number[]; observed: bigint; count: bigint; peak: bigint };
export type PoolActivityStatus = 'AVAILABLE' | 'SYNCING' | 'STALE' | 'EMPTY';
export type PoolActivityFreshnessBasis = 'INDEXED_BLOCK' | 'LATEST_SWAP' | 'STATIC_SNAPSHOT';
interface Activity {
  startTime: string; endTime: string; bucketSeconds: number; coverage: boolean[]; covered: number;
  source: string; lastIndexedAt: string; lastSyncedAt: string; indexedThroughBlock: string; freshnessBasis: PoolActivityFreshnessBasis; status: PoolActivityStatus;
  series: Map<string, PoolSeries>;
}
function check(valid: unknown): asserts valid {
  if (!valid) throw new Error('Invalid pool activity response.');
}
function record(value: unknown): value is Record<string, unknown> { return !!value && typeof value === 'object'; }
export function parseActivity(value: unknown, book: RouteBook, window: TapeWindow): Activity {
  check(record(value) && value.chainId === book.chainId && typeof value.token === 'string' && value.token.toLowerCase() === book.stock.address.toLowerCase() && value.window === window);
  const { startTime, endTime, bucketSeconds, coverage, pools, source, lastIndexedAt, status } = value;
  const lastSyncedAt = typeof value.lastSyncedAt === 'string' ? value.lastSyncedAt : lastIndexedAt;
  const configuredFreshnessBasis = value.freshnessBasis;
  const freshnessBasis = configuredFreshnessBasis === undefined
    ? source === 'RPC_INDEXER' ? 'INDEXED_BLOCK' : 'STATIC_SNAPSHOT'
    : configuredFreshnessBasis;
  check(typeof startTime === 'string' && typeof endTime === 'string' && typeof source === 'string' && source.length > 0
    && typeof lastIndexedAt === 'string' && typeof lastSyncedAt === 'string' && (freshnessBasis === 'INDEXED_BLOCK' || freshnessBasis === 'LATEST_SWAP' || freshnessBasis === 'STATIC_SNAPSHOT')
    && typeof bucketSeconds === 'number' && Number.isSafeInteger(bucketSeconds) && bucketSeconds > 0);
  check(Date.parse(endTime) > Date.parse(startTime) && Number.isFinite(Date.parse(lastIndexedAt))
    && Number.isFinite(Date.parse(lastSyncedAt)));
  check(status === 'AVAILABLE' || status === 'SYNCING' || status === 'STALE' || status === 'EMPTY');
  const windowSeconds = (window === '24h' ? 24 : 7 * 24) * 3600;
  check(Date.parse(endTime) - Date.parse(startTime) === windowSeconds * 1000 && windowSeconds % bucketSeconds === 0);
  check(Array.isArray(coverage) && coverage.length === windowSeconds / bucketSeconds && coverage.every(c => typeof c === 'boolean') && Array.isArray(pools));
  const ids = new Set(book.routes.map(route => route.poolId.toLowerCase()));
  const series = new Map<string, PoolSeries>();
  for (const pool of pools) {
    check(record(pool) && typeof pool.poolId === 'string' && ids.has(pool.poolId.toLowerCase()) && !series.has(pool.poolId.toLowerCase()));
    const { volumeRaw, swapCount } = pool;
    check(Array.isArray(volumeRaw) && Array.isArray(swapCount) && volumeRaw.length === coverage.length && swapCount.length === coverage.length);
    let observed = 0n, count = 0n, peak = 0n;
    const volume = volumeRaw.map((raw, i) => {
      check(typeof raw === 'string' && /^\d+$/.test(raw) && Number.isSafeInteger(swapCount[i]) && swapCount[i] >= 0);
      const amount = BigInt(raw);
      if (coverage[i]) { observed += amount; count += BigInt(swapCount[i]); if (amount > peak) peak = amount; }
      return amount;
    });
    series.set(pool.poolId.toLowerCase(), { volume, swaps: swapCount, observed, count, peak });
  }
  const indexedThroughBlock = value.indexedThroughBlock === undefined ? '0' : value.indexedThroughBlock;
  check(typeof indexedThroughBlock === 'string' && /^(0|[1-9][0-9]*)$/.test(indexedThroughBlock));
  return { startTime, endTime, bucketSeconds, coverage, covered: coverage.filter(Boolean).length, source, lastIndexedAt, lastSyncedAt, indexedThroughBlock, freshnessBasis, status, series };
}
export async function readActivity(book: RouteBook, window: TapeWindow, signal: AbortSignal) {
  await Promise.resolve(); signal.throwIfAborted();
  const response = await fetch(`/api/chains/${book.chainId}/tokens/${book.stock.address}/pool-activity?window=${window}`, { signal, cache: 'no-store' });
  const payload = await response.text();
  if (!response.ok) throw activityFailure(response.status, payload);
  let body: unknown;
  try {
    body = JSON.parse(payload);
  } catch {
    throw new Error('Invalid pool activity response.');
  }
  return parseActivity(body, book, window);
}
function activityFailure(status: number, payload: string): Error {
  try {
    const body: unknown = JSON.parse(payload);
    if (body && typeof body === 'object') {
      const record = body as Record<string, unknown>;
      const code = typeof record.code === 'string' ? record.code : undefined;
      const detail = typeof record.detail === 'string' ? record.detail : undefined;
      if (code && detail) return new Error(`${code}: ${detail}`);
      if (code) return new Error(code);
      if (detail) return new Error(detail);
    }
  } catch {
    // Fall back to the HTTP status when the dependency returned a non-JSON error.
  }
  return new Error(`HTTP ${status}`);
}

export function usdg(raw: bigint) {
  const fraction = (raw % 1000000n).toString().padStart(6, '0').replace(/0+$/, '');
  return `${(raw / 1000000n).toLocaleString('en-US')}${fraction ? `.${fraction}` : ''} USDG`;
}
