"use client";

import { useEffect, useMemo, useState } from "react";
import {
  readSecurityReviewQueue,
  submitSecurityReview,
  type SecurityReviewItem,
  type SecurityReviewStatus,
} from "./security-review-api";
import "./review-console.css";

const STATUS_OPTIONS: SecurityReviewStatus[] = [
  "PENDING",
  "APPROVED",
  "REJECTED",
  "RETIRED",
];

function formatDate(value: string | null): string {
  return value ? new Date(value).toLocaleString() : "Not reviewed";
}

export function SecurityReviewConsole() {
  const [token, setToken] = useState("");
  const [reviewer, setReviewer] = useState("");
  const [reason, setReason] = useState("");
  const [items, setItems] = useState<SecurityReviewItem[]>([]);
  const [selectedAddress, setSelectedAddress] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<
    "ALL" | SecurityReviewStatus
  >("PENDING");
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    const savedToken = window.sessionStorage.getItem("asset-review-token");
    const savedReviewer = window.sessionStorage.getItem(
      "asset-review-reviewer",
    );
    if (savedToken) setToken(savedToken);
    if (savedReviewer) setReviewer(savedReviewer);
  }, []);

  const visibleItems = useMemo(
    () =>
      items.filter(
        (item) => statusFilter === "ALL" || item.reviewStatus === statusFilter,
      ),
    [items, statusFilter],
  );
  const selected =
    items.find((item) => item.contractAddress === selectedAddress) ??
    visibleItems[0] ??
    null;

  async function loadQueue() {
    if (!token.trim()) {
      setError("Enter the review token first.");
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const nextItems = await readSecurityReviewQueue(token.trim());
      setItems(nextItems);
      window.sessionStorage.setItem("asset-review-token", token.trim());
      window.sessionStorage.setItem("asset-review-reviewer", reviewer.trim());
      if (!selectedAddress && nextItems[0])
        setSelectedAddress(nextItems[0].contractAddress);
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Security review queue unavailable.",
      );
    } finally {
      setLoading(false);
    }
  }

  async function applyReview(targetStatus: SecurityReviewStatus) {
    if (!selected) return;
    if (!reviewer.trim() || !reason.trim()) {
      setError("Reviewer and reason are required.");
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const updated = await submitSecurityReview(
        selected.chainId,
        selected.contractAddress,
        token.trim(),
        {
          targetStatus,
          securityType: selected.securityType,
          cik: selected.cik ?? selected.candidateCik ?? "",
          legalName: selected.legalName ?? selected.candidateLegalName ?? "",
          displayName:
            selected.displayName ??
            selected.legalName ??
            selected.candidateLegalName ??
            "",
          exchange: selected.exchange,
          sector: selected.sector,
          industry: selected.industry,
          website: selected.website,
          sourceSet: selected.sourceSet,
          reviewer: reviewer.trim(),
          reason: reason.trim(),
          ticker: selected.ticker,
        },
      );
      setItems((current) =>
        current.map((item) =>
          item.contractAddress === updated.contractAddress ? updated : item,
        ),
      );
      setReason("");
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Security review transition failed.",
      );
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="review-console">
      <header className="review-header">
        <div>
          <p className="review-kicker">OPERATIONS / SECURITY MASTER</p>
          <h1>Security mapping review</h1>
          <p>
            Only approved mappings publish company context to the asset
            homepage.
          </p>
        </div>
        <span className="review-security-badge">Internal review surface</span>
      </header>

      <section className="review-credentials" aria-label="Review authorization">
        <label>
          Admin token
          <input
            type="password"
            value={token}
            onChange={(event) => setToken(event.target.value)}
          />
        </label>
        <label>
          Reviewer
          <input
            value={reviewer}
            onChange={(event) => setReviewer(event.target.value)}
            placeholder="ops@stocktokendesk"
          />
        </label>
        <button type="button" onClick={loadQueue} disabled={loading}>
          {loading ? "Loading…" : "Load queue"}
        </button>
      </section>

      {error && (
        <p className="review-error" role="alert">
          {error}
        </p>
      )}

      <section className="review-layout">
        <div className="review-list-panel">
          <div className="review-list-toolbar">
            <h2>Candidate queue</h2>
            <select
              aria-label="Filter security review status"
              value={statusFilter}
              onChange={(event) =>
                setStatusFilter(
                  event.target.value as "ALL" | SecurityReviewStatus,
                )
              }
            >
              <option value="PENDING">Pending</option>
              <option value="ALL">All statuses</option>
              {STATUS_OPTIONS.filter((status) => status !== "PENDING").map(
                (status) => (
                  <option key={status} value={status}>
                    {status}
                  </option>
                ),
              )}
            </select>
          </div>
          <div className="review-list">
            {visibleItems.length === 0 && (
              <p className="review-empty">
                No security candidates in this view.
              </p>
            )}
            {visibleItems.map((item) => (
              <button
                className={`review-row ${selected?.contractAddress === item.contractAddress ? "is-selected" : ""}`}
                key={item.contractAddress}
                type="button"
                onClick={() => setSelectedAddress(item.contractAddress)}
              >
                <span>
                  <strong>{item.ticker}</strong>
                  <small>{item.candidateLegalName ?? item.tokenName}</small>
                </span>
                <span
                  className={`review-status review-status-${item.reviewStatus.toLowerCase()}`}
                >
                  {item.reviewStatus}
                </span>
              </button>
            ))}
          </div>
        </div>

        <div className="review-detail-panel">
          {!selected && (
            <p className="review-empty">
              Load the queue to begin reviewing security mappings.
            </p>
          )}
          {selected && (
            <>
              <div className="review-detail-heading">
                <div>
                  <p className="review-kicker">{selected.ticker} / RHJ</p>
                  <h2>{selected.candidateLegalName ?? selected.tokenName}</h2>
                  <code>{selected.contractAddress}</code>
                </div>
                <span
                  className={`review-status review-status-${selected.reviewStatus.toLowerCase()}`}
                >
                  {selected.reviewStatus}
                </span>
              </div>
              <dl className="review-facts">
                <div>
                  <dt>Candidate</dt>
                  <dd>{selected.candidateStatus}</dd>
                </div>
                <div>
                  <dt>CIK</dt>
                  <dd>{selected.cik ?? selected.candidateCik ?? "Missing"}</dd>
                </div>
                {selected.fundSeriesId && (
                  <>
                    <div>
                      <dt>Fund registrant CIK</dt>
                      <dd>{selected.fundRegistrantCik ?? "Missing"}</dd>
                    </div>
                    <div>
                      <dt>Series ID</dt>
                      <dd>{selected.fundSeriesId}</dd>
                    </div>
                    <div>
                      <dt>Class ID</dt>
                      <dd>{selected.fundClassId ?? "Missing"}</dd>
                    </div>
                    <div>
                      <dt>Fund evidence</dt>
                      <dd>{selected.fundQualityStatus ?? "Missing"}</dd>
                    </div>
                  </>
                )}
                <div>
                  <dt>Sources</dt>
                  <dd>{selected.sourceSet.join(", ") || "Missing"}</dd>
                </div>
                <div>
                  <dt>Exchange</dt>
                  <dd>{selected.exchange ?? "Not reviewed"}</dd>
                </div>
                <div>
                  <dt>Last reviewer</dt>
                  <dd>{selected.reviewer ?? "Not reviewed"}</dd>
                </div>
                <div>
                  <dt>Reviewed at</dt>
                  <dd>{formatDate(selected.reviewedAt)}</dd>
                </div>
              </dl>
              <div className="review-actions">
                <label>
                  Decision reason
                  <textarea
                    value={reason}
                    onChange={(event) => setReason(event.target.value)}
                    placeholder="Explain the evidence or decision."
                  />
                </label>
                <div className="review-buttons">
                  <button
                    type="button"
                    onClick={() => applyReview("APPROVED")}
                    disabled={loading}
                  >
                    Approve and publish
                  </button>
                  <button
                    type="button"
                    className="danger"
                    onClick={() => applyReview("REJECTED")}
                    disabled={loading}
                  >
                    Reject
                  </button>
                  <button
                    type="button"
                    className="quiet"
                    onClick={() => applyReview("RETIRED")}
                    disabled={loading}
                  >
                    Retire
                  </button>
                </div>
              </div>
              <div className="review-history">
                <h3>Immutable history</h3>
                {selected.events.map((event) => (
                  <article key={event.eventId}>
                    <div>
                      <strong>
                        {event.previousStatus ?? "INITIAL"} → {event.nextStatus}
                      </strong>
                      <span>{formatDate(event.occurredAt)}</span>
                    </div>
                    <p>{event.reason}</p>
                    <small>{event.reviewer}</small>
                  </article>
                ))}
              </div>
            </>
          )}
        </div>
      </section>
    </main>
  );
}
