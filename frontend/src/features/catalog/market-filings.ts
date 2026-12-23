export interface MarketFiling {
  id: string;
  title: string;
  occurredAt: string;
  sourceUrl: string;
}

const SEC_URL = /^https:\/\/www\.sec\.gov\//;

function parseMarketFiling(value: unknown): MarketFiling | null {
  if (!value || typeof value !== 'object') return null;
  const item = value as Record<string, unknown>;
  if (typeof item.id !== 'string' || item.id.length === 0 ||
      typeof item.title !== 'string' || item.title.length === 0 ||
      typeof item.occurredAt !== 'string' || Number.isNaN(Date.parse(item.occurredAt)) ||
      typeof item.sourceUrl !== 'string' || !SEC_URL.test(item.sourceUrl)) return null;
  return {id: item.id, title: item.title, occurredAt: item.occurredAt, sourceUrl: item.sourceUrl};
}

export async function readMarketFilings(chainId: number, address: string, signal: AbortSignal): Promise<MarketFiling[]> {
  const response = await fetch(`/api/chains/${chainId}/tokens/${address}/events`, {signal, cache: 'no-store'});
  if (!response.ok) {
    const requestId = response.headers.get('X-Request-Id');
    throw new Error(`Market filings unavailable (HTTP ${response.status}).${requestId ? ` Request ID: ${requestId}` : ''}`);
  }
  const data: unknown = await response.json();
  if (!Array.isArray(data)) throw new Error('Invalid market filings response.');
  const filings = data.map(parseMarketFiling);
  if (filings.some(filing => filing === null)) throw new Error('Invalid market filings response.');
  return filings.filter((filing): filing is MarketFiling => filing !== null);
}
