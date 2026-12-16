'use client';
import { useQuery } from '@tanstack/react-query';
import type { Candidate } from './api';

type Discovery = {
  chainId: number;
  cutoffBlock: number;
  cutoffTime: string;
  tokens: Record<string, { uid: string; v3: number; v4: number }>;
};

async function readDiscovery(signal: AbortSignal): Promise<Discovery> {
  const response = await fetch('/historical-pools.json', {
    signal,
    integrity: 'sha256-VGJbzTyt6H9rOsxmDXnaeqG4CmWDcQ1PrmSNhT1msJw='
  });
  if (!response.ok) throw new Error(`Historical pool discovery unavailable (HTTP ${response.status}).`);
  return response.json();
}

export function HistoricalDiscovery({ token }: { token: Candidate }) {
  const query = useQuery({
    queryKey: ['historical-pool-discovery'],
    queryFn: ({ signal }) => readDiscovery(signal),
    staleTime: Infinity
  });
  const snapshot = query.data;
  const record = snapshot?.tokens[token.contractAddress.toLowerCase()];
  const matched = snapshot?.chainId === token.chainId && record?.uid === token.rhjUid.toLowerCase();
  return <section aria-labelledby="discovery-title">
    <h2 id="discovery-title">Historical pool discovery</h2>
    {query.isPending && <p role="status">Loading historical pool counts…</p>}
    {query.isError && <p role="alert">Historical discovery unavailable. <button onClick={() => query.refetch()}>Retry discovery</button></p>}
    {snapshot && (matched && record ? <>
      <dl><div><dt>Uniswap V3 pools created</dt><dd>{record.v3}</dd></div>
        <div><dt>Uniswap V4 pools initialized</dt><dd>{record.v4}</dd></div></dl>
      <p>Frozen discovery through block {snapshot.cutoffBlock} · <time dateTime={snapshot.cutoffTime}>{new Date(snapshot.cutoffTime).toISOString()}</time>. Current liquidity and quote availability require separate checks.</p>
    </> : <p>No matching historical discovery record for this token.</p>)}
  </section>;
}
