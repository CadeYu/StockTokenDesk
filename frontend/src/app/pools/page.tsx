import { ProtocolPage } from '../../features/navigation/protocol-page';

export default function PoolsPage() {
  return <ProtocolPage eyebrow="02 / LIQUIDITY" title="Pool explorer" description="Compare observed RHJ / USDG liquidity before you choose a route." status="Indexing layer ready" actionLabel="Browse markets" actionHref="/" metrics={[
    { label: 'Supported protocols', value: 'V3 + V4', detail: 'Pool discovery stays protocol-aware' },
    { label: 'Route selection', value: 'User-led', detail: 'You choose the pool to review' },
    { label: 'Data policy', value: 'Observed', detail: 'Unknown volume is never shown as zero' },
  ]} surfaces={[
    { label: 'Pool discovery', title: 'Find the pools that actually matter', detail: 'Open a token market to inspect its V3 and V4 pool inventory, fees and observed activity.', state: 'READY' },
    { label: 'Quote comparison', title: 'Compare before you sign', detail: 'Select a pool and compare quotes at the same chain observation before reviewing calldata.', state: 'READY' },
    { label: 'Activity tape', title: 'See where trading happened', detail: 'Activity coverage, freshness and missing buckets remain visible beside every pool.', state: 'READY' },
  ]} nextTitle="Start from an asset" nextDetail="Pool identity is meaningful only in the context of a RHJ token and its USDG route. Choose a market to load the verified pool inventory." />;
}
