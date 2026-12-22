"use client";

import { useMemo, useState } from "react";
import { readFinancialCoverage, type FinancialCoverageAsset, type FinancialCoverageReport, type FinancialCoverageStatus } from "./financial-coverage-api";
import "./financial-coverage-console.css";

const STATUS_OPTIONS: Array<"ALL" | FinancialCoverageStatus> = [
  "ALL",
  "FINANCIAL_READY",
  "NO_FINANCIAL_OBSERVATION",
  "SECURITY_REVIEW_REQUIRED",
  "FUND_REVIEW_REQUIRED",
  "FUND_PROFILE_READY",
];

function formatStatus(status: FinancialCoverageStatus): string {
  return status.replaceAll("_", " ");
}

function formatPeriod(value: string | null): string {
  return value ?? "—";
}

function assetHomepagePath(asset: FinancialCoverageAsset): string {
  return `/market/${asset.chainId}/${asset.contractAddress}`;
}

function isVisible(asset: FinancialCoverageAsset, query: string, status: "ALL" | FinancialCoverageStatus): boolean {
  const normalizedQuery = query.trim().toLowerCase();
  return (status === "ALL" || asset.status === status)
    && (!normalizedQuery || asset.ticker.toLowerCase().includes(normalizedQuery)
      || asset.tokenName.toLowerCase().includes(normalizedQuery));
}

export function FinancialCoverageConsole() {
  const [token, setToken] = useState("");
  const [report, setReport] = useState<FinancialCoverageReport | null>(null);
  const [status, setStatus] = useState<"ALL" | FinancialCoverageStatus>("ALL");
  const [query, setQuery] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const visibleAssets = useMemo(
    () => report?.assets.filter(asset => isVisible(asset, query, status)) ?? [],
    [report, query, status],
  );

  async function loadReport() {
    if (!token.trim()) {
      setError("Enter the review token first.");
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const nextReport = await readFinancialCoverage(token.trim());
      setReport(nextReport);
      window.sessionStorage.setItem("asset-review-token", token.trim());
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : "Financial coverage unavailable.");
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="coverage-console">
      <header className="coverage-header">
        <div>
          <p className="coverage-kicker">OPERATIONS / FINANCIAL COVERAGE</p>
          <h1>Financial coverage</h1>
          <p>Read-only verification of SEC Company Facts coverage across the RHJ catalog.</p>
        </div>
        <span className="coverage-badge">Internal review surface</span>
      </header>

      <section className="coverage-credentials" aria-label="Review authorization">
        <label>
          Admin token
          <input type="password" value={token} onChange={event => setToken(event.target.value)} />
        </label>
        <button type="button" onClick={loadReport} disabled={loading}>
          {loading ? "Loading…" : "Load report"}
        </button>
      </section>

      {error && <p className="coverage-error" role="alert">{error}</p>}

      {report && (
        <>
          <section className="coverage-summary" aria-label="Financial coverage summary">
            <article><strong>{report.totalAssets}</strong><span>Total assets</span></article>
            <article className="is-ready"><strong>{report.readyAssets}</strong><span>Financial ready</span></article>
            <article className="is-fund"><strong>{report.fundProfileAssets}</strong><span>Fund profile ready</span></article>
            <article className="is-missing"><strong>{report.noObservationAssets}</strong><span>No observation</span></article>
            <article className="is-review"><strong>{report.securityReviewRequiredAssets}</strong><span>Security review</span></article>
            <article className="is-fund"><strong>{report.fundReviewRequiredAssets}</strong><span>Fund review</span></article>
          </section>

          <section className="coverage-table-panel">
            <div className="coverage-toolbar">
              <label>Search ticker<input value={query} onChange={event => setQuery(event.target.value)} placeholder="AAPL" /></label>
              <label>Status<select value={status} onChange={event => setStatus(event.target.value as "ALL" | FinancialCoverageStatus)}>
                {STATUS_OPTIONS.map(option => <option key={option} value={option}>{option === "ALL" ? "All statuses" : formatStatus(option)}</option>)}
              </select></label>
              <span>{visibleAssets.length} of {report.totalAssets} assets</span>
            </div>
            <div className="coverage-table-wrap">
              <table>
                <thead><tr><th>Ticker</th><th>Coverage status</th><th>Metrics</th><th>Latest period</th><th>Reason</th><th>Security</th><th>Fund identity</th><th>Homepage</th></tr></thead>
                <tbody>
                  {visibleAssets.map(asset => <tr key={`${asset.chainId}:${asset.contractAddress}`}>
                    <td><a className="coverage-ticker-link" href={assetHomepagePath(asset)}>{asset.ticker}</a><small>{asset.tokenName}</small></td>
                    <td><span className={`coverage-status coverage-status-${asset.status.toLowerCase()}`}>{formatStatus(asset.status)}</span></td>
                    <td>{asset.verifiedMetricCount}</td>
                    <td>{formatPeriod(asset.latestPeriodEnd)}</td><td>{asset.reason}</td>
                    <td>{asset.securityStatus}</td>
                    <td>{asset.fundQualityStatus}</td>
                    <td><a className="coverage-homepage-link" href={assetHomepagePath(asset)}>Open asset page ↗</a></td>
                  </tr>)}
                </tbody>
              </table>
              {visibleAssets.length === 0 && <p className="coverage-empty">No assets match this filter.</p>}
            </div>
          </section>
        </>
      )}
    </main>
  );
}
