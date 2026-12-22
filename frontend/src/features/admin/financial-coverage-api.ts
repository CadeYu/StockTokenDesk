export type FinancialCoverageStatus =
  | "FINANCIAL_READY"
  | "NO_FINANCIAL_OBSERVATION"
  | "SECURITY_REVIEW_REQUIRED"
  | "FUND_REVIEW_REQUIRED"
  | "FUND_PROFILE_READY";

export interface FinancialCoverageAsset {
  chainId: number;
  contractAddress: string;
  ticker: string;
  tokenName: string;
  status: FinancialCoverageStatus;
  securityStatus: string;
  fundQualityStatus: string;
  securityType: string | null;
  verifiedMetricCount: number;
  reason: string;
  latestPeriodEnd: string | null;
}

export interface FinancialCoverageReport {
  totalAssets: number;
  readyAssets: number;
  fundProfileAssets: number;
  noObservationAssets: number;
  securityReviewRequiredAssets: number;
  fundReviewRequiredAssets: number;
  assets: FinancialCoverageAsset[];
}

const STATUSES: ReadonlySet<string> = new Set([
  "FINANCIAL_READY",
  "NO_FINANCIAL_OBSERVATION",
  "SECURITY_REVIEW_REQUIRED",
  "FUND_REVIEW_REQUIRED",
  "FUND_PROFILE_READY",
]);

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function parseAsset(value: unknown): FinancialCoverageAsset {
  if (!isRecord(value) || typeof value.chainId !== "number" || typeof value.contractAddress !== "string"
      || typeof value.ticker !== "string" || typeof value.tokenName !== "string"
      || typeof value.status !== "string" || !STATUSES.has(value.status)
      || typeof value.securityStatus !== "string" || typeof value.fundQualityStatus !== "string"
      || (value.securityType !== null && typeof value.securityType !== "string")
      || typeof value.verifiedMetricCount !== "number" || typeof value.reason !== "string"
      || (value.latestPeriodEnd !== null && typeof value.latestPeriodEnd !== "string")) {
    throw new Error("Financial coverage API returned an invalid asset.");
  }
  return {
    chainId: value.chainId,
    contractAddress: value.contractAddress,
    ticker: value.ticker,
    tokenName: value.tokenName,
    status: value.status as FinancialCoverageStatus,
    securityStatus: value.securityStatus,
    fundQualityStatus: value.fundQualityStatus,
    securityType: value.securityType as string | null,
    verifiedMetricCount: value.verifiedMetricCount,
    latestPeriodEnd: value.latestPeriodEnd,
    reason: value.reason,
  };
}

function parseReport(value: unknown): FinancialCoverageReport {
  if (!isRecord(value) || typeof value.totalAssets !== "number" || typeof value.readyAssets !== "number"
      || typeof value.fundProfileAssets !== "number" || typeof value.noObservationAssets !== "number" || typeof value.securityReviewRequiredAssets !== "number"
      || typeof value.fundReviewRequiredAssets !== "number" || !Array.isArray(value.assets)) {
    throw new Error("Financial coverage API returned an invalid report.");
  }
  return {
    totalAssets: value.totalAssets,
    readyAssets: value.readyAssets,
    fundProfileAssets: value.fundProfileAssets,
    noObservationAssets: value.noObservationAssets,
    securityReviewRequiredAssets: value.securityReviewRequiredAssets,
    fundReviewRequiredAssets: value.fundReviewRequiredAssets,
    assets: value.assets.map(parseAsset),
  };
}

export async function readFinancialCoverage(token: string): Promise<FinancialCoverageReport> {
  const response = await fetch("/api/admin/financial-coverage", {
    headers: { "X-Asset-Review-Token": token, "Content-Type": "application/json" },
    cache: "no-store",
  });
  if (!response.ok) throw new Error(`Financial coverage API unavailable (HTTP ${response.status}).`);
  return parseReport(await response.json() as unknown);
}
