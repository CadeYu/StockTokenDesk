'use client';

import { useEffect, useMemo, useState } from 'react';
import { readReviewQueue, submitReview, type AssetReviewItem, type ReviewStatus } from './review-api';
import './review-console.css';

const STATUS_OPTIONS: ReviewStatus[] = ['APPROVED', 'REJECTED', 'DRAFT', 'RETIRED'];

function formatDate(value: string | null): string {
  return value ? new Date(value).toLocaleString() : 'Not reviewed';
}

export function ReviewConsole() {
  const [token, setToken] = useState('');
  const [reviewer, setReviewer] = useState('');
  const [reason, setReason] = useState('');
  const [items, setItems] = useState<AssetReviewItem[]>([]);
  const [selectedAddress, setSelectedAddress] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<'ALL' | ReviewStatus>('DRAFT');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    const savedToken = window.sessionStorage.getItem('asset-review-token');
    const savedReviewer = window.sessionStorage.getItem('asset-review-reviewer');
    if (savedToken) setToken(savedToken);
    if (savedReviewer) setReviewer(savedReviewer);
  }, []);

  const visibleItems = useMemo(() => items.filter(item => statusFilter === 'ALL' || item.reviewStatus === statusFilter), [items, statusFilter]);
  const selected = items.find(item => item.contractAddress === selectedAddress) ?? visibleItems[0] ?? null;

  async function loadQueue() {
    if (!token.trim()) {
      setError('Enter the review token first.');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const nextItems = await readReviewQueue(token.trim());
      setItems(nextItems);
      window.sessionStorage.setItem('asset-review-token', token.trim());
      window.sessionStorage.setItem('asset-review-reviewer', reviewer.trim());
      if (!selectedAddress && nextItems[0]) setSelectedAddress(nextItems[0].contractAddress);
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : 'Review queue unavailable.');
    } finally {
      setLoading(false);
    }
  }

  async function applyReview(targetStatus: ReviewStatus) {
    if (!selected) return;
    if (!reviewer.trim() || !reason.trim()) {
      setError('Reviewer and reason are required.');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const updated = await submitReview(selected.chainId, selected.contractAddress, token.trim(), targetStatus,
        reviewer.trim(), reason.trim());
      setItems(current => current.map(item => item.contractAddress === updated.contractAddress ? updated : item));
      setReason('');
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : 'Review transition failed.');
    } finally {
      setLoading(false);
    }
  }

  return <main className="review-console">
    <header className="review-header">
      <div>
        <p className="review-kicker">OPERATIONS / ASSET PRESENTATIONS</p>
        <h1>Review console</h1>
        <p>Only approved presentation data reaches the public asset homepage.</p>
      </div>
      <span className="review-security-badge">Internal review surface</span>
    </header>

    <section className="review-credentials" aria-label="Review authorization">
      <label>Admin token<input type="password" value={token} onChange={event => setToken(event.target.value)} /></label>
      <label>Reviewer<input value={reviewer} onChange={event => setReviewer(event.target.value)} placeholder="ops@stocktokendesk" /></label>
      <button type="button" onClick={loadQueue} disabled={loading}>{loading ? 'Loading…' : 'Load queue'}</button>
    </section>

    {error && <p className="review-error" role="alert">{error}</p>}

    <section className="review-layout">
      <div className="review-list-panel">
        <div className="review-list-toolbar">
          <h2>Presentation queue</h2>
          <select aria-label="Filter review status" value={statusFilter} onChange={event => setStatusFilter(event.target.value as 'ALL' | ReviewStatus)}>
            <option value="DRAFT">Drafts</option><option value="ALL">All statuses</option>
            {STATUS_OPTIONS.filter(status => status !== 'DRAFT').map(status => <option key={status} value={status}>{status}</option>)}
          </select>
        </div>
        <div className="review-list">
          {visibleItems.length === 0 && <p className="review-empty">No presentation records in this view.</p>}
          {visibleItems.map(item => <button className={`review-row ${selected?.contractAddress === item.contractAddress ? 'is-selected' : ''}`} key={item.contractAddress} type="button" onClick={() => setSelectedAddress(item.contractAddress)}>
            <span><strong>{item.ticker}</strong><small>{item.companyName}</small></span>
            <span className={`review-status review-status-${item.reviewStatus.toLowerCase()}`}>{item.reviewStatus}</span>
          </button>)}
        </div>
      </div>

      <div className="review-detail-panel">
        {!selected && <p className="review-empty">Load the queue to begin reviewing asset presentation data.</p>}
        {selected && <>
          <div className="review-detail-heading"><div><p className="review-kicker">{selected.ticker} / RHJ</p><h2>{selected.companyName}</h2><code>{selected.contractAddress}</code></div><span className={`review-status review-status-${selected.reviewStatus.toLowerCase()}`}>{selected.reviewStatus}</span></div>
          <dl className="review-facts"><div><dt>Source</dt><dd>{selected.sourceName}</dd></div><div><dt>Last reviewer</dt><dd>{selected.reviewedBy ?? 'Not reviewed'}</dd></div><div><dt>Reviewed at</dt><dd>{formatDate(selected.reviewedAt)}</dd></div></dl>
          <div className="review-actions"><label>Reason<textarea value={reason} onChange={event => setReason(event.target.value)} placeholder="Explain the evidence or decision." /></label><div className="review-buttons"><button type="button" onClick={() => applyReview('APPROVED')} disabled={loading}>Approve</button><button type="button" className="danger" onClick={() => applyReview('REJECTED')} disabled={loading}>Reject</button><button type="button" className="quiet" onClick={() => applyReview('RETIRED')} disabled={loading}>Retire</button></div></div>
          <div className="review-history"><h3>Immutable history</h3>{selected.events.map(event => <article key={event.eventId}><div><strong>{event.previousStatus ?? 'INITIAL'} → {event.nextStatus}</strong><span>{formatDate(event.occurredAt)}</span></div><p>{event.reason}</p><small>{event.reviewer}</small></article>)}</div>
        </>}
      </div>
    </section>
  </main>;
}
