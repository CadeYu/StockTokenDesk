'use client';

import Link from 'next/link';
import {useSearchParams, useRouter} from 'next/navigation';
import {useQuery} from '@tanstack/react-query';
import {useEffect, useRef} from 'react';
import {readCatalog} from './api';
import { SystemNotice } from '../../components/system-notice';

export function Directory() {
    const term = useSearchParams().get('q') ?? '';
    const router = useRouter();
    const search = useRef<HTMLInputElement>(null);
    const rows = useRef<HTMLDivElement>(null);
    const query = useQuery({
        queryKey: ['catalog', 'search', term],
        queryFn: ({signal}) => readCatalog(`?q=${encodeURIComponent(term)}`, signal)
    });
    useEffect(() => {
        function shortcuts(event: KeyboardEvent) {
            if (event.isComposing || event.altKey || event.ctrlKey || event.metaKey) return;
            const links = Array.from(rows.current?.querySelectorAll('a') ?? []);
            if (event.key === '/' && document.activeElement !== search.current) {
                event.preventDefault();
                search.current?.focus();
            }
            if (event.key === 'Enter' && document.activeElement === search.current && links[0]) router.push(links[0].pathname + links[0].search);
            if (['ArrowDown', 'ArrowUp'].includes(event.key) && links.length) {
                event.preventDefault();
                const index = links.indexOf(document.activeElement as HTMLAnchorElement);
                links[Math.max(0, Math.min(links.length - 1, index + (event.key === 'ArrowDown' ? 1 : -1)))].focus();
            }
        }

        document.addEventListener('keydown', shortcuts);
        return () => document.removeEventListener('keydown', shortcuts);
    }, [router]);
    const candidateCount = query.data?.candidates.length ?? 0;
    const snapshotLabel = query.data?.observedDate ? `Snapshot ${query.data.observedDate}` : 'Awaiting snapshot';
    return <div className="directory-page">
        <section className="directory-hero" aria-labelledby="directory-title">
            <div className="directory-hero-copy">
                <div className="page-eyebrow">01 / RHJ TOKEN UNIVERSE</div>
                <h1 id="directory-title">Markets</h1>
                <p>Discover tokenized equities on Robinhood Chain, inspect the underlying asset context, then choose the pool and route yourself.</p>
                <div className="directory-hero-actions"><Link className="primary-button" href="#asset-list">Browse assets <span aria-hidden="true">↓</span></Link><span className="keyboard-hint"><kbd>/</kbd> to search</span></div>
            </div>
            <div className="directory-orbit" aria-label="Markets summary">
                <span className="orbit-ring orbit-ring-large" aria-hidden="true" />
                <span className="orbit-ring orbit-ring-small" aria-hidden="true" />
                <strong>{query.data?.status === 'FOUND' ? candidateCount : '—'}</strong>
                <small>visible assets</small>
            </div>
        </section>
        <section className="directory-panel" id="asset-list" aria-labelledby="asset-list-title">
            <div className="directory-panel-heading"><div><div className="section-kicker">MARKET DIRECTORY</div><h2 id="asset-list-title">Choose an asset</h2></div><div className="directory-panel-meta"><span className="live-dot" aria-hidden="true" />{snapshotLabel}</div></div>
            <label className="directory-search">Search ticker, company or token name<input autoComplete="off" type="search" ref={search} value={term}
                                                 maxLength={256} onChange={event => {
            const value = event.target.value;
            window.history.replaceState(null, '', value ? `/markets?q=${encodeURIComponent(value)}` : '/markets');
        }} placeholder="RBLX, TTWO…"/></label>
            {query.isPending && <SystemNotice role="status" tone="loading" title="Loading directory">Loading directory…</SystemNotice>}
            {query.isError && <SystemNotice role="alert" tone="error" title="Catalog unavailable" action={<button onClick={() => query.refetch()}>Retry</button>}>{query.error.message}</SystemNotice>}
            {query.data && <><p
                role="status">{query.data.status === 'NO_SNAPSHOT' ? 'No published snapshot.' : query.data.status === 'NO_MATCH' ? 'No matches.' : `${candidateCount} candidates`} {query.data.observedDate && ` · Snapshot ${query.data.observedDate}`}</p>
                <div ref={rows} className="directory-rows">{query.data.candidates.map(token => <Link className="row asset-row"
                                                                      key={`${token.chainId}/${token.contractAddress}`}
                                                                      href={`/market/${token.chainId}/${token.contractAddress}${term ? `?q=${encodeURIComponent(term)}` : ''}`}><span className="asset-row-symbol">{token.ticker}</span><span className="asset-row-name"><strong>{token.tokenName}</strong><small>RHJ Stock Token · Chain {token.chainId}</small></span><small className="asset-row-status">Mapping review required <span aria-hidden="true">↗</span></small></Link>)}</div>
            </>}
        </section>
    </div>;
}
