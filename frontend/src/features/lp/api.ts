import { formatAmount, type Asset, type RouteBook } from '../trade/quotes';
export type Book = RouteBook;
export interface Filing { id: string; title: string; occurredAt: string; sourceUrl: string }
export const coverageLabels = { COMPLETE: 'Complete coverage.', PARTIAL: 'Partial coverage.', REORG_PENDING: 'Reorg pending.', TIME_COVERAGE_UNKNOWN: 'Time coverage unknown.' };
type Count = number | string;
interface Swap { height: Count; transactionHash: string; logIndex: Count; stockAmountRaw: string; settlementAmountRaw: string; executionPrice: string | null; inRange: boolean | null }
interface Report { coverage: keyof typeof coverageLabels; gaps: { from: Count; to: Count }[]; swaps: Swap[]; insideCount: Count | null; outsideCount: Count | null; unclassifiedCount: Count | null }
export interface Replay { normalizedFromTime: string; normalizedToTime: string; resolvedFromBlock: number | null; resolvedToBlock: number | null; analysis: Report }
const address = /^0x[\da-f]{40}$/i;
export const decimal = /^\d+(?:\.\d+)?$/;
function check(ok: unknown, message: string): asserts ok { if (!ok) throw new Error(message); }
function count(value: unknown) { return typeof value === 'number' ? Number.isSafeInteger(value) && value >= 0 : typeof value === 'string' && /^\d+$/.test(value); }
function asset(value: Asset | null): value is Asset {
  return !!value && address.test(value.address) && typeof value.symbol === 'string' && !!value.symbol && Number.isInteger(value.decimals) && value.decimals >= 0 && value.decimals <= 255;
}
async function read(path: string, signal: AbortSignal) {
  const response = await fetch(path, { signal, cache: 'no-store', headers: { Accept: 'application/json' } });
  if (!response.ok) {
    const body = await response.json().catch(() => null);
    const id = body?.requestId || response.headers.get('X-Request-Id');
    throw new Error(`${body?.code || body?.detail || body?.reason || `HTTP ${response.status}`}.${id ? ` Request ID: ${id}` : ''}`);
  }
  return response.json();
}
export async function readEvents(book: Book, signal: AbortSignal): Promise<Filing[]> {
  const rows = await read(`/api/chains/${book.chainId}/tokens/${book.stock.address}/events`, signal);
  const invalid = 'Invalid market event response.';
  check(Array.isArray(rows), invalid);
  const seen = new Set<string>();
  for (const row of rows) {
    check(typeof row?.id === 'string' && row.id && !seen.has(row.id) && typeof row.title === 'string' && row.title && /(Z|[+-]\d\d:\d\d)$/i.test(row.occurredAt) && Date.parse(row.occurredAt) % 1000 === 0 && new URL(row.sourceUrl).protocol === 'https:', invalid);
    seen.add(row.id);
  }
  return rows;
}
export async function readReplay(book: Book, pool: string, query: URLSearchParams, signal: AbortSignal): Promise<Replay> {
  const data = await read(`/api/chains/${book.chainId}/v3/pools/${pool}/range-analysis/time?${query}`, signal);
  for (const [field, normalized] of [['fromTime', data.normalizedFromTime], ['toTime', data.normalizedToTime]]) {
    check(data[field] === query.get(field) && Date.parse(normalized) === Date.parse(data[field]), 'Response time window does not match this request.');
  }
  const { analysis: a, resolvedFromBlock: start, resolvedToBlock: end } = data;
  check(a?.chainId === book.chainId && a.pool?.toLowerCase() === pool.toLowerCase() && a.lower === query.get('lower') && a.upper === query.get('upper'), 'Range analysis response does not match this request.');
  check(start === null && end === null || Number.isSafeInteger(start) && Number.isSafeInteger(end) && start >= 0 && end >= start, 'Invalid resolved block range.');
  const invalid = 'Invalid range analysis response.';
  check(Object.hasOwn(coverageLabels, a.coverage) && Array.isArray(a.gaps) && Array.isArray(a.swaps), invalid);
  for (const role of ['stock', 'settlement'] as const) check(asset(a[role]) && a[role].address.toLowerCase() === book[role].address.toLowerCase() && a[role].decimals === book[role].decimals, `Invalid ${role} asset for this window.`);
  for (const gap of a.gaps) check(count(gap.from) && count(gap.to) && BigInt(gap.to) >= BigInt(gap.from), invalid);
  if (a.coverage === 'COMPLETE') {
    check(!a.gaps.length && [a.insideCount, a.outsideCount, a.unclassifiedCount].every(count), invalid);
    check(total(a) === BigInt(a.swaps.length), 'Swap count does not match the window total.');
  }
  if (a.coverage === 'PARTIAL' || a.coverage === 'COMPLETE') for (const swap of a.swaps) {
    check(count(swap.height) && count(swap.logIndex) && /^0x[\da-f]{64}$/i.test(swap.transactionHash) && [swap.stockAmountRaw, swap.settlementAmountRaw].every(value => typeof value === 'string' && /^-?\d+$/.test(value)) && (swap.executionPrice === null && swap.inRange === null || typeof swap.executionPrice === 'string' && decimal.test(swap.executionPrice) && typeof swap.inRange === 'boolean'), invalid);
  }
  return data;
}
export function total(a: Report) {
  if (a.insideCount === null || a.outsideCount === null || a.unclassifiedCount === null) throw new Error('Window totals unavailable.');
  return BigInt(a.insideCount) + BigInt(a.outsideCount) + BigInt(a.unclassifiedCount);
}
export function magnitude(raw: string) { const n = BigInt(raw); return n < 0n ? -n : n; }
export function amount(n: bigint, asset: Asset) {
  return formatAmount(String(n), asset);
}
