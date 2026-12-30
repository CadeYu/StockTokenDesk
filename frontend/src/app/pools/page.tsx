import { ProtocolPage } from '../../features/navigation/protocol-page';

export default function PoolsPage() {
  return <ProtocolPage eyebrow="02 / LIQUIDITY" title="Pool explorer" description="Compare observed RHJ / USDG liquidity before you choose a route." status="Indexing layer ready" actionLabel="Browse markets" actionHref="/" metrics={[
    { label: 'Supported protocols', value: 'V3 + V4', detail: 'Pool discovery stays protocol-aware' },
    { label: 'Route selection', value: 'User-led', detail: 'You choose the pool to review' },
    { label: 'Data policy', value: 'Observed', detail: 'Unknown is never shown as zero' },
  ]} />;
}
