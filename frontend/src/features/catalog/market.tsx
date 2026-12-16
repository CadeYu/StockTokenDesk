'use client';
import Link from 'next/link';
import {useSearchParams} from 'next/navigation';
import {useQuery} from '@tanstack/react-query';
import {Trade} from '../trade/Trade';
import {LpAnalysis} from '../lp';
import {HistoricalDiscovery} from './historical-discovery';
import {readCatalog} from './api';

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
    return <><Link href={term ? `/?q=${encodeURIComponent(term)}` : '/'}>← Stock directory</Link>
        {query.isPending && <p role="status">Loading market…</p>}
        {query.isError && <p role="alert">{query.error.message}
            <button onClick={() => query.refetch()}>Retry</button>
        </p>}
        {query.data && !token &&
            <p>{query.data.status === 'NO_SNAPSHOT' ? 'No published snapshot.' : 'Token not found in the current catalog.'}</p>}
        {token && <><h1>{token.ticker}</h1><p>{token.tokenName}</p>
            <dl>{Object.entries({
                'Chain ID': token.chainId,
                'Contract address': token.contractAddress,
                'RHJ UID': token.rhjUid,
                'Snapshot observed': query.data?.observedDate,
                'Security mapping': 'Review required',
                'Underlying reference price': 'Unavailable'
            }).map(([label, value]) => <div key={label}>
                <dt>{label}</dt>
                <dd>{value}</dd>
            </div>)}</dl>
            <nav aria-label="Market sections"><a href="#trade">Trade</a><a href="#lp-analysis">LP analysis</a><a
                href="#discovery-title">Pool discovery</a></nav>
            <div id="trade"><Trade key={`trade/${chain}/${address}`} chainId={chain} address={address}
                                   symbol={token.ticker}/></div>
            <div id="lp-analysis"><LpAnalysis key={`lp/${chain}/${address}`} chainId={chain} address={address}
                                              symbol={token.ticker}/></div>
            <HistoricalDiscovery token={token}/></>}
    </>;
}
