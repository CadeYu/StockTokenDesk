import { useQuery } from '@tanstack/react-query';
import { parseBook, parseQuote, type RouteBook, type Route, type Terms } from './quotes';

import { check, describe } from '../wallet/request-failure.mjs';

async function read(url: string, signal: AbortSignal, summary: string, retry: string): Promise<unknown> {
  try {
    const response = await fetch(url, { signal, cache: 'no-store', headers: { Accept: 'application/json' } });
    await check(response);
    return await response.json();
  } catch (error) {
    throw new Error(describe(error, summary, retry), { cause: error });
  }
}
async function loadBook(chain: string, token: string, signal: AbortSignal) {
  if (!/^[1-9]\d*$/.test(chain) || !Number.isSafeInteger(Number(chain)) || !/^0x[0-9a-f]{40}$/i.test(token)) throw new Error('Invalid market identity.');
  // Skip the fetch if all observers unsubscribe during the initial mount.
  await Promise.resolve();
  signal.throwIfAborted();
  return parseBook(await read(`/api/chains/${chain}/tokens/${token}/quote-routes`, signal, 'Quote routes unavailable.', 'Retry quote routes.'), chain, token);
}
export function useRouteBook(chainId: string, address: string) {
  const token = address.toLowerCase();
  return useQuery({
    queryKey: ['quote-routes', chainId, token],
    queryFn: ({ signal }) => loadBook(chainId, token, signal),
    refetchOnWindowFocus: false,
    refetchOnReconnect: false
  });
}
export async function loadQuote(book: RouteBook, route: Route, terms: Terms, signal: AbortSignal) {
  const query = new URLSearchParams({ direction: terms.direction, amountInRaw: terms.amountInRaw, slippageBps: String(terms.slippageBps) });
  const url = `/api/chains/${book.chainId}/${route.protocol}/pools/${route.poolId}/quote?${query}`;
  return parseQuote(await read(url, signal, 'Quote unavailable for this pool.', 'Refresh quotes or choose another quoted pool.'), book, route, terms);
}
