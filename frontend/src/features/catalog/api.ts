export interface Candidate {
  chainId: number;
  contractAddress: string;
  rhjUid: string;
  ticker: string;
  tokenName: string;
  mappingStatus: 'REVIEW_REQUIRED';
}
export interface CatalogResult {
  status: 'FOUND' | 'NO_MATCH' | 'NO_SNAPSHOT';
  observedDate: string | null;
  candidates: Candidate[];
}
export const tokenAddress = /^0x[0-9a-f]{40}$/i;
function isCandidate(value: unknown): value is Candidate {
  if (!value || typeof value !== 'object') return false;
  const item = value as Record<string, unknown>;
  return Number.isSafeInteger(item.chainId) && Number(item.chainId) > 0 &&
    typeof item.contractAddress === 'string' && tokenAddress.test(item.contractAddress) &&
    typeof item.rhjUid === 'string' && typeof item.ticker === 'string' &&
    typeof item.tokenName === 'string' && item.mappingStatus === 'REVIEW_REQUIRED';
}
export async function readCatalog(path: string, signal: AbortSignal): Promise<CatalogResult> {
  const response = await fetch(`/api/catalog${path}`, { signal, cache: 'no-store' });
  if (!response.ok && response.status !== 404) {
    const id = response.headers.get('X-Request-Id');
    throw new Error(`Catalog unavailable (HTTP ${response.status}).${id ? ` Request ID: ${id}` : ''}`);
  }
  const data = await response.json();
  if (!data || !['FOUND','NO_MATCH','NO_SNAPSHOT'].includes(data.status) ||
      !Array.isArray(data.candidates) || !data.candidates.every(isCandidate) ||
      (data.status === 'FOUND') !== (data.candidates.length > 0) ||
      (response.status === 404 && data.status !== 'NO_MATCH') ||
      (data.status === 'NO_SNAPSHOT' ? data.observedDate !== null : !/^\d{4}-\d{2}-\d{2}$/.test(data.observedDate))) {
    throw new Error('Invalid catalog response.');
  }
  return data;
}
