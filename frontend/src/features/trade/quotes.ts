export interface Asset { address: string; symbol: string; decimals: number }
export interface Route { protocol: 'v3' | 'v4'; poolId: string; feePips: number; quoter: string; quoteSupported?: boolean; executionReviewed?: boolean; tickSpacing?: number; hooks?: string }
export interface RouteBook {
  chainId: number; stock: Asset; settlement: Asset; routes: Route[]; localFork: boolean; mainnetExecution: boolean;
  inventory?: { cutoffBlock: number; cutoffTime: string };
}
export interface Terms { direction: 'BUY' | 'SELL'; input: Asset; output: Asset; amountInRaw: string; slippageBps: number }
interface QuoteFields {
  executable: false; chainId: number; quoter: string; direction: Terms['direction']; tokenIn: Asset; tokenOut: Asset;
  amountInRaw: string; expectedOutRaw: string; minimumOutRaw: string; slippageBps: number;
  blockNumber: number; blockHash: string; observedAt: string;
}
export type QuotePreview = QuoteFields & (
  | { kind: 'V3_EXACT_INPUT_PREVIEW'; pool: string; feePips: number }
  | { kind: 'V4_EXACT_INPUT_PREVIEW'; poolId: string; poolManager: string;
      poolKey: { currency0: string; currency1: string; feePips: number; tickSpacing: number; hooks: string } }
);

const address = /^0x[0-9a-f]{40}$/i;
const hash = /^0x[0-9a-f]{64}$/i;
const dynamicFee = 8388608;
export function feeLabel(route: Route) { return route.feePips === dynamicFee ? 'Dynamic fee' : `${route.feePips / 10000}%`; }
const uint256Limit = 2n ** 256n;
function match(condition: unknown): asserts condition {
  if (!condition) throw new Error('Response does not match this request. Refresh to retry.');
}
function record(value: unknown): value is Record<string, unknown> { return !!value && typeof value === 'object'; }
function matches(pattern: RegExp, value: unknown): value is string { return typeof value === 'string' && pattern.test(value); }
function same(value: unknown, expected: string): boolean { return typeof value === 'string' && value.toLowerCase() === expected.toLowerCase(); }
function integer(value: unknown, min: number, max = Number.MAX_SAFE_INTEGER): value is number {
  return typeof value === 'number' && Number.isSafeInteger(value) && value >= min && value <= max;
}
function asset(value: unknown): value is Asset {
  return record(value) && matches(address, value.address) && typeof value.symbol === 'string' && value.symbol.length > 0 && integer(value.decimals, 0, 255);
}
function sameAsset(value: unknown, expected: Asset) {
  return asset(value) && same(value.address, expected.address) && value.symbol === expected.symbol && value.decimals === expected.decimals;
}
export function parseBook(value: unknown, chainId: string, token: string): RouteBook | null {
  match(record(value) && value.chainId === Number(chainId) && Array.isArray(value.routes));
  if (value.stock != null) match(record(value.stock) && same(value.stock.address, token));
  if (value.routes.length === 0) return null;
  match(asset(value.stock) && asset(value.settlement) && !same(value.stock.address, value.settlement.address));
  const ids = new Set<string>();
  const routes = value.routes.map((r: unknown): Route => {
    match(record(r) && (r.protocol === 'v3' || r.protocol === 'v4') && matches(r.protocol === 'v3' ? address : hash, r.poolId) &&
      (r.quoteSupported === undefined || typeof r.quoteSupported === 'boolean') &&
      (r.executionReviewed === undefined || typeof r.executionReviewed === 'boolean') &&
      matches(address, r.quoter) && (r.tickSpacing == null || integer(r.tickSpacing, 1, 32767)) && (r.hooks == null || matches(address, r.hooks)) &&
      (integer(r.feePips, 0, 1_000_000) || (r.protocol === 'v4' && r.feePips === dynamicFee && r.quoteSupported === false)) && !ids.has(r.poolId.toLowerCase()));
    ids.add(r.poolId.toLowerCase());
    return { protocol: r.protocol, poolId: r.poolId, quoter: r.quoter, tickSpacing: r.tickSpacing ?? undefined, hooks: r.hooks ?? undefined, feePips: r.feePips, quoteSupported: r.quoteSupported, executionReviewed: r.executionReviewed };
  });
  let inventory: RouteBook['inventory'];
  if (value.metadata != null) {
    const info = value.metadata;
    match(record(info) && integer(info.cutoffBlock, 0) && typeof info.cutoffTime === 'string' && Number.isFinite(Date.parse(info.cutoffTime)));
    inventory = { cutoffBlock: info.cutoffBlock, cutoffTime: info.cutoffTime };
  }
  return { inventory, chainId: Number(chainId), stock: value.stock, settlement: value.settlement, routes,
    localFork: value.localFork === true, mainnetExecution: value.mainnetExecution === true };
}
export function quoteTerms(book: RouteBook, direction: Terms['direction'], amount: string, slippage: string): Terms {
  const [input, output] = direction === 'BUY' ? [book.settlement, book.stock] : [book.stock, book.settlement];
  if (!/^(?:\d+(?:\.\d*)?|\.\d+)$/.test(amount)) throw new Error('Enter a positive decimal amount.');
  const [whole, fraction = ''] = amount.split('.');
  if (fraction.length > input.decimals) throw new Error(`Use at most ${input.decimals} decimal places.`);
  const raw = BigInt((whole || '0') + fraction.padEnd(input.decimals, '0'));
  if (raw === 0n || raw >= uint256Limit) throw new Error('Amount is outside the supported input range.');
  if (!/^\d{1,4}$/.test(slippage)) throw new Error('Enter whole basis points from 0 to 9999.');
  return { direction, input, output, amountInRaw: raw.toString(), slippageBps: Number(slippage) };
}
export function parseQuote(q: unknown, book: RouteBook, route: Route, terms: Terms): QuotePreview {
  match(record(q) && q.executable === false && q.chainId === book.chainId && same(q.quoter, route.quoter) && q.direction === terms.direction &&
    sameAsset(q.tokenIn, terms.input) && sameAsset(q.tokenOut, terms.output) && q.amountInRaw === terms.amountInRaw && q.slippageBps === terms.slippageBps &&
    integer(q.blockNumber, 0) && matches(hash, q.blockHash) && typeof q.observedAt === 'string' && Number.isFinite(Date.parse(q.observedAt)) &&
    matches(/^[1-9]\d{0,77}$/, q.expectedOutRaw) && matches(/^[1-9]\d{0,77}$/, q.minimumOutRaw));
  match(BigInt(q.expectedOutRaw) < uint256Limit && BigInt(q.minimumOutRaw) === BigInt(q.expectedOutRaw) * BigInt(10000 - terms.slippageBps) / 10000n);
  const fields: QuoteFields = { executable: false, chainId: book.chainId, quoter: route.quoter, direction: terms.direction, tokenIn: terms.input,
    tokenOut: terms.output, amountInRaw: terms.amountInRaw, expectedOutRaw: q.expectedOutRaw, minimumOutRaw: q.minimumOutRaw,
    slippageBps: terms.slippageBps, blockNumber: q.blockNumber, blockHash: q.blockHash, observedAt: q.observedAt };
  if (route.protocol === 'v3') {
    match(q.kind === 'V3_EXACT_INPUT_PREVIEW' && same(q.pool, route.poolId) && q.feePips === route.feePips);
    return { ...fields, kind: q.kind, pool: route.poolId, feePips: route.feePips };
  }
  const [currency0, currency1] = [book.stock.address, book.settlement.address].map(s => s.toLowerCase()).sort();
  const key = q.poolKey;
  match(q.kind === 'V4_EXACT_INPUT_PREVIEW' && same(q.poolId, route.poolId) && matches(address, q.poolManager) && record(key) &&
    same(key.currency0, currency0) && same(key.currency1, currency1) && key.feePips === route.feePips && integer(key.tickSpacing, 1, 32767) && matches(address, key.hooks) &&
    (route.tickSpacing === undefined || route.tickSpacing === key.tickSpacing) && (route.hooks === undefined || same(key.hooks, route.hooks)));
  return { ...fields, kind: q.kind, poolId: route.poolId, poolManager: q.poolManager,
    poolKey: { currency0, currency1, feePips: route.feePips, tickSpacing: key.tickSpacing, hooks: key.hooks } };
}
export function formatAmount(raw: string, asset: Asset) {
  const units = raw.padStart(asset.decimals + 1, '0');
  const point = units.length - asset.decimals;
  const fraction = units.slice(point).replace(/0+$/, '');
  return `${units.slice(0, point)}${fraction ? '.' + fraction : ''} ${asset.symbol}`;
}
