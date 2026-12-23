export type SecurityReviewStatus =
  "PENDING" | "APPROVED" | "REJECTED" | "RETIRED";

export interface SecurityReviewEvent {
  eventId: number;
  previousStatus: SecurityReviewStatus | null;
  nextStatus: SecurityReviewStatus;
  reviewer: string;
  reason: string;
  occurredAt: string;
}

export interface SecurityReviewItem {
  chainId: number;
  contractAddress: string;
  ticker: string;
  tokenName: string;
  candidateStatus: "VERIFIED" | "REVIEW_REQUIRED" | "UNAVAILABLE";
  candidateCik: string | null;
  candidateLegalName: string | null;
  fundRegistrantCik: string | null;
  fundSeriesId: string | null;
  fundClassId: string | null;
  fundQualityStatus: "VERIFIED" | "REVIEW_REQUIRED" | "UNAVAILABLE" | null;
  securityType: "EQUITY" | "ETF" | "OTHER" | null;
  cik: string | null;
  legalName: string | null;
  displayName: string | null;
  exchange: string | null;
  sector: string | null;
  industry: string | null;
  website: string | null;
  sourceSet: string[];
  reviewStatus: SecurityReviewStatus;
  reviewer: string | null;
  reason: string | null;
  reviewedAt: string | null;
  updatedAt: string;
  events: SecurityReviewEvent[];
}

async function request<T>(
  path: string,
  token: string,
  init?: RequestInit,
): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: {
      ...(init?.headers ?? {}),
      "X-Asset-Review-Token": token,
      "Content-Type": "application/json",
    },
    cache: "no-store",
  });
  if (!response.ok)
    throw new Error(
      `Security review API unavailable (HTTP ${response.status}).`,
    );
  return response.json() as Promise<T>;
}

export function readSecurityReviewQueue(
  token: string,
): Promise<SecurityReviewItem[]> {
  return request<SecurityReviewItem[]>(
    "/api/admin/security-master-reviews/queue",
    token,
  );
}

export function submitSecurityReview(
  chainId: number,
  address: string,
  token: string,
  payload: Omit<
    SecurityReviewItem,
    | "chainId"
    | "contractAddress"
    | "tokenName"
    | "candidateStatus"
    | "candidateCik"
    | "candidateLegalName"
    | "fundRegistrantCik"
    | "fundSeriesId"
    | "fundClassId"
    | "fundQualityStatus"
    | "reviewStatus"
    | "reviewer"
    | "reason"
    | "reviewedAt"
    | "updatedAt"
    | "events"
    | "sourceSet"
  > & {
    targetStatus: SecurityReviewStatus;
    sourceSet: string[];
    reviewer: string;
    reason: string;
  },
): Promise<SecurityReviewItem> {
  return request<SecurityReviewItem>(
    `/api/admin/security-master-reviews/${chainId}/${address}/review`,
    token,
    {
      method: "POST",
      body: JSON.stringify(payload),
    },
  );
}
