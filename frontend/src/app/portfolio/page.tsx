import { ProtocolPage } from '../../features/navigation/protocol-page';

export default function PortfolioPage() {
  return <ProtocolPage eyebrow="04 / YOUR POSITIONS" title="Portfolio" description="Review wallet positions, LP income and execution history in one place." status="Wallet not connected" actionLabel="Browse markets" actionHref="/" metrics={[
    { label: 'Wallet state', value: 'Read-only', detail: 'No address or signature requested' },
    { label: 'LP accounting', value: 'Planned', detail: 'Fee attribution requires position evidence' },
    { label: 'Execution', value: 'User signed', detail: 'StockTokenDesk never holds private keys' },
  ]} surfaces={[
    { label: 'Wallet positions', title: 'Bring your address, not your keys', detail: 'A future read-only view will inspect public balances and keep wallet connection separate from transaction signing.', state: 'PLANNED' },
    { label: 'LP income', title: 'Trace fees back to swaps', detail: 'LP income needs a real position identity and indexed fee-growth evidence before it can be presented as earned.', state: 'REVIEW' },
    { label: 'Execution history', title: 'Keep the signed path auditable', detail: 'Quotes, calldata, signatures and receipts stay tied to the user wallet and never become custodial state.', state: 'READY' },
  ]} nextTitle="Browse a market first" nextDetail="Connect a wallet only when you are ready to inspect or sign. The market pages remain useful in read-only mode." />;
}
