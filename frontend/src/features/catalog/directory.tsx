'use client';
import Link from 'next/link';
import {useSearchParams, useRouter} from 'next/navigation';
import {useQuery} from '@tanstack/react-query';
import {useEffect, useRef} from 'react';
import {readCatalog} from './api';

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
    return <><small>Markets / RHJ Stock Tokens</small><h1>Stock directory</h1>
        <label>Search ticker or token name<input autoComplete="off" type="search" ref={search} value={term}
                                                 maxLength={256} onChange={event => {
            const value = event.target.value;
            window.history.replaceState(null, '', value ? `/?q=${encodeURIComponent(value)}` : '/');
        }} placeholder="RBLX, TTWO…"/></label>
        {query.isPending && <p role="status">Loading directory…</p>}
        {query.isError && <p role="alert">{query.error.message}
            <button onClick={() => query.refetch()}>Retry</button>
        </p>}
        {query.data && <><p
            role="status">{query.data.status === 'NO_SNAPSHOT' ? 'No published snapshot.' : query.data.status === 'NO_MATCH' ? 'No matches.' : `${query.data.candidates.length} candidates`} {query.data.observedDate && ` · Snapshot ${query.data.observedDate}`}</p>
            <div ref={rows}>{query.data.candidates.map(token => <Link className="row"
                                                                      key={`${token.chainId}/${token.contractAddress}`}
                                                                      href={`/market/${token.chainId}/${token.contractAddress}${term ? `?q=${encodeURIComponent(term)}` : ''}`}><strong>{token.ticker}</strong><span>{token.tokenName}</span><small>Mapping
                review required ›</small></Link>)}</div>
        </>}
    </>;
}
