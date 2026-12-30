import { ProtocolPage } from '../../features/navigation/protocol-page';

export default function PerpsPage() {
  return <ProtocolPage eyebrow="03 / MARKET SENTIMENT" title="Perpetuals" description="A focused view for long / short positioning across on-chain equity venues." status="Research mode" actionLabel="Explore markets" actionHref="/" metrics={[
    { label: 'Market coverage', value: 'Planned', detail: 'XYZ, Lighter and Variational' },
    { label: 'Position signal', value: 'Pending', detail: 'Direction split needs verified source data' },
    { label: 'Interpretation', value: 'Neutral', detail: 'Positioning is not a price forecast' },
  ]} surfaces={[
    { label: 'Venue coverage', title: 'One lens across perp venues', detail: 'The future surface will normalize venue-specific position and open-interest evidence without merging incompatible definitions.', state: 'PLANNED' },
    { label: 'Long / short split', title: 'Make direction visible', detail: 'A directional signal can be shown only when the source exposes a defensible long-versus-short split.', state: 'REVIEW' },
    { label: 'RWA context', title: 'Connect sentiment to token markets', detail: 'Perp positioning will link back to the RHJ token market without presenting it as correlation or investment advice.', state: 'PLANNED' },
  ]} nextTitle="Inspect the underlying market" nextDetail="Perpetual positioning is not published as a live signal yet. Use the Markets surface for verified token identity, pool discovery and quote review." />;
}
