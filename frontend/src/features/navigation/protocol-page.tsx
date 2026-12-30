import Link from 'next/link';

type ProtocolPageProps = {
  eyebrow: string;
  title: string;
  description: string;
  status: string;
  actionLabel: string;
  actionHref: string;
  metrics: readonly { label: string; value: string; detail: string }[];
};

export function ProtocolPage({ eyebrow, title, description, status, actionLabel, actionHref, metrics }: ProtocolPageProps) {
  return <div className="protocol-page">
    <div className="page-eyebrow">{eyebrow}</div>
    <div className="page-heading">
      <div><h1>{title}</h1><p>{description}</p></div>
      <span className="status-pill"><i aria-hidden="true" />{status}</span>
    </div>
    <div className="metric-grid">{metrics.map(metric => <article className="metric-card" key={metric.label}><small>{metric.label}</small><strong>{metric.value}</strong><span>{metric.detail}</span></article>)}</div>
    <section className="empty-workbench" aria-label={`${title} status`}>
      <div className="empty-icon" aria-hidden="true">◌</div>
      <div><h2>Built for the next module</h2><p>This surface is ready for live protocol data. Nothing here is presented as live until its source, freshness and coverage are available.</p><Link className="primary-button" href={actionHref}>{actionLabel}<span aria-hidden="true">→</span></Link></div>
    </section>
  </div>;
}
