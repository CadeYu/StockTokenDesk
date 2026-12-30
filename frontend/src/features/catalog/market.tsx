'use client';

import Link from 'next/link';
import {useSearchParams} from 'next/navigation';
import {useQuery} from '@tanstack/react-query';
import {Trade} from '../trade/Trade';
import {HistoricalDiscovery} from './historical-discovery';
import {AssetOverview} from './asset-overview';
import {readCatalog} from './api';
import { SystemNotice } from '../../components/system-notice';

export function Market({chain, address}: { chain: string; address: string }) {
    const term = useSearchParams().get('q');
    const query = useQuery({
        queryKey: ['catalog', 'market', chain, address], queryFn: async ({signal}) => {
            const result = await readCatalog(`/${chain}/${address}`, signal);
            if (result.status === 'FOUND' && (result.candidates.length !== 1 || String(result.candidates[0].chainId) !== chain || result.candidates[0].contractAddress.toLowerCase() !== address)) {
                throw new Error('Catalog returned a different market identity.');
            }
            return result;
        }
    });
    const token = query.data?.candidates[0];
    return <>
        <Link href={term ? `/markets?q=${encodeURIComponent(term)}` : '/markets'}>← Stock directory</Link>
        {query.isPending && <SystemNotice role="status" tone="loading" title="Loading market">Loading market…</SystemNotice>}
        {query.isError && <SystemNotice role="alert" tone="error" title="Market unavailable" action={<button onClick={() => query.refetch()}>Retry</button>}>{query.error.message}</SystemNotice>}
        {query.data && !token &&
            <SystemNotice role="status" tone="empty" title={query.data.status === 'NO_SNAPSHOT' ? 'No published snapshot' : 'Asset not found'}>{query.data.status === 'NO_SNAPSHOT' ? 'No published snapshot.' : 'Token not found in the current catalog.'}</SystemNotice>}
        {token && <AssetOverview token={token} observedDate={query.data?.observedDate ?? null}>
            <section className="market-section" aria-labelledby="market-title">
                <div className="market-workspace-head">
                    <div>
                        <div className="section-kicker">04 / ON-CHAIN MARKET</div>
                        <h2 id="market-title">Choose a route, then review the transaction</h2>
                        <p>The API compares available Uniswap routes. Your wallet signs only after the selected quote and calldata are reviewed.</p>
                    </div>
                    <nav className="market-workspace-nav" aria-label="Market sections">
                        <a href="#asset-overview">Overview</a><a href="#trade">Trade</a><a href="#discovery-title">Pool discovery</a>
                    </nav>
                </div>
                <div id="trade"><Trade key={`trade/${chain}/${address}`} chainId={chain} address={address}
                                       symbol={token.ticker}/></div>
                <HistoricalDiscovery token={token}/>
            </section>
        </AssetOverview>}
    </>;
}
