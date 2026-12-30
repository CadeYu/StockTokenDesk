import { ProtocolPage } from '../../features/navigation/protocol-page';

export default function PerpsPage() {
  return <ProtocolPage eyebrow="03 / MARKET SENTIMENT" title="Perpetuals" description="A focused view for long / short positioning across on-chain equity venues." status="Research mode" actionLabel="Explore markets" actionHref="/" metrics={[
    { label: 'Market coverage', value: 'Planned', detail: 'XYZ, Lighter and Variational' },
    { label: 'Position signal', value: 'Pending', detail: 'Direction split needs verified source data' },
    { label: 'Interpretation', value: 'Neutral', detail: 'Positioning is not a price forecast' },
  ]} />;
}
