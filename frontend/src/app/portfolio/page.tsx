import { ProtocolPage } from '../../features/navigation/protocol-page';

export default function PortfolioPage() {
  return <ProtocolPage eyebrow="04 / YOUR POSITIONS" title="Portfolio" description="Review wallet positions, LP income and execution history in one place." status="Wallet not connected" actionLabel="Browse markets" actionHref="/" metrics={[
    { label: 'Wallet state', value: 'Read-only', detail: 'No address or signature requested' },
    { label: 'LP accounting', value: 'Planned', detail: 'Fee attribution requires position evidence' },
    { label: 'Execution', value: 'User signed', detail: 'StockTokenDesk never holds private keys' },
  ]} />;
}
