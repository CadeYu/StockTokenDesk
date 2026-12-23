export type ReviewStatus = 'DRAFT' | 'APPROVED' | 'REJECTED' | 'RETIRED';

export interface AssetReviewEvent {
  eventId: number;
  previousStatus: ReviewStatus | null;
  nextStatus: ReviewStatus;
  reviewer: string;
  reason: string;
  occurredAt: string;
}

export interface AssetReviewItem {
  chainId: number;
  contractAddress: string;
  ticker: string;
  companyName: string;
  reviewStatus: ReviewStatus;
  sourceName: string;
  sourceUrl: string | null;
  reviewedAt: string | null;
  reviewedBy: string | null;
  updatedAt: string;
  events: AssetReviewEvent[];
}

async function request<T>(path: string, token: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: { ...(init?.headers ?? {}), 'X-Asset-Review-Token': token, 'Content-Type': 'application/json' },
    cache: 'no-store'
  });
  if (!response.ok) throw new Error(`Review API unavailable (HTTP ${response.status}).`);
  return response.json() as Promise<T>;
}

export function readReviewQueue(token: string): Promise<AssetReviewItem[]> {
  return request<AssetReviewItem[]>('/api/admin/asset-presentations/queue', token);
}

export function submitReview(chainId: number, address: string, token: string, targetStatus: ReviewStatus,
                            reviewer: string, reason: string): Promise<AssetReviewItem> {
  return request<AssetReviewItem>(`/api/admin/asset-presentations/${chainId}/${address}/review`, token, {
    method: 'POST',
    body: JSON.stringify({ targetStatus, reviewer, reason })
  });
}
