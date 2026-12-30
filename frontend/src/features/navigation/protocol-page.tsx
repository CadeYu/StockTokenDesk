import Link from 'next/link';

type ProtocolMetric = { label: string; value: string; detail: string };
type ProtocolSurface = { label: string; title: string; detail: string; state: 'READY' | 'REVIEW' | 'PLANNED' };

type ProtocolPageProps = {
  eyebrow: string;
  title: string;
  description: string;
  status: string;
  actionLabel: string;
  actionHref: string;
  metrics: readonly ProtocolMetric[];
  surfaces: readonly ProtocolSurface[];
  nextTitle: string;
  nextDetail: string;
};

const stateLabel: Record<ProtocolSurface['state'], string> = {
  READY: 'Ready',
  REVIEW: 'Review required',
  PLANNED: 'Planned',
};

export function ProtocolPage({
  eyebrow,
  title,
  description,
  status,
  actionLabel,
  actionHref,
  metrics,
  surfaces,
  nextTitle,
  nextDetail,
}: ProtocolPageProps) {
  return <div className="protocol-page">
    <header className="protocol-hero">
      <div className="protocol-hero-copy">
        <div className="page-eyebrow">{eyebrow}</div>
        <div className="protocol-heading-row">
          <div><h1>{title}</h1><p>{description}</p></div>
          <span className="status-pill"><i aria-hidden="true" />{status}</span>
        </div>
      </div>
      <div className="protocol-hero-signal" aria-label={`${title} surface status`}>
        <span className="signal-ring signal-ring-large" aria-hidden="true" />
        <span className="signal-ring signal-ring-small" aria-hidden="true" />
        <strong>{metrics.length.toString().padStart(2, '0')}</strong>
        <small>tracked surfaces</small>
      </div>
    </header>

    <div className="metric-grid">{metrics.map(metric => <article className="metric-card" key={metric.label}>
      <small>{metric.label}</small><strong>{metric.value}</strong><span>{metric.detail}</span>
    </article>)}</div>

    <div className="protocol-content-grid">
      <section className="protocol-panel" aria-labelledby="surface-map-title">
        <div className="panel-heading"><div><div className="section-kicker">SURFACE MAP</div><h2 id="surface-map-title">What this workspace can do</h2></div><span className="panel-code">{surfaces.length.toString().padStart(2, '0')} modules</span></div>
        <div className="surface-list">{surfaces.map((surface, index) => <article className="surface-card" key={surface.label}>
          <span className="surface-index">{String(index + 1).padStart(2, '0')}</span>
          <div className="surface-copy"><small>{surface.label}</small><h3>{surface.title}</h3><p>{surface.detail}</p></div>
          <span className={`surface-state surface-state-${surface.state.toLowerCase()}`}>{stateLabel[surface.state]}</span>
        </article>)}</div>
      </section>

      <aside className="protocol-panel protocol-next" aria-labelledby="next-step-title">
        <div className="section-kicker">NEXT ACTION</div>
        <h2 id="next-step-title">{nextTitle}</h2>
        <p>{nextDetail}</p>
        <Link className="primary-button" href={actionHref}>{actionLabel}<span aria-hidden="true">→</span></Link>
        <div className="protocol-note"><span className="note-mark" aria-hidden="true">i</span><p>Every value on this surface keeps its source and freshness boundary. Unavailable data stays unavailable.</p></div>
      </aside>
    </div>
  </div>;
}
