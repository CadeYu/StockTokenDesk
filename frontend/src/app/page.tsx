import Link from 'next/link';

const principles = [
  { index: '01', label: 'DISCOVER', title: 'Find the tokenized equity', detail: 'Explore the RHJ token universe and open the real-world context behind every asset.' },
  { index: '02', label: 'COMPARE', title: 'Read the market before you trade', detail: 'See V3 and V4 pools, activity coverage and comparable quotes in one deliberate flow.' },
  { index: '03', label: 'EXECUTE', title: 'Sign only what you understand', detail: 'Review the route, calldata and chain observation. Your wallet stays in control.' },
];

const marketNodes = [
  { label: 'AAPL', x: '12%', y: '18%', tone: 'node-blue' },
  { label: 'RBLX', x: '70%', y: '10%', tone: 'node-mint' },
  { label: 'TTWO', x: '76%', y: '70%', tone: 'node-violet' },
  { label: 'USDG', x: '18%', y: '72%', tone: 'node-gold' },
];

export default function LandingPage() {
  return <div className="landing-page">
    <section className="landing-hero" aria-labelledby="landing-title">
      <div className="landing-hero-copy">
        <div className="landing-eyebrow"><span className="hero-pulse" aria-hidden="true" />ONCHAIN EQUITY TERMINAL <span>·</span> ROBINHOOD CHAIN</div>
        <h1 id="landing-title">Public markets,<br /><em>reframed onchain.</em></h1>
        <p className="landing-lede">StockTokenDesk turns tokenized equities into a market you can actually read — identity, liquidity and execution in one calm, precise workspace.</p>
        <div className="landing-actions"><Link className="landing-primary" href="/markets">Explore markets <span aria-hidden="true">↗</span></Link><a className="landing-secondary" href="#how-it-works">See how it works <span aria-hidden="true">↓</span></a></div>
        <div className="landing-proof"><span><i aria-hidden="true" />Read-only by default</span><span>V3 + V4 aware</span><span>User-signed execution</span></div>
      </div>
      <div className="landing-orbit" aria-label="StockTokenDesk market map">
        <div className="orbit-core"><span className="orbit-core-mark">S</span><strong>RHJ</strong><small>CHAIN 4663</small></div>
        <div className="orbit-line orbit-line-one" aria-hidden="true" /><div className="orbit-line orbit-line-two" aria-hidden="true" />
        {marketNodes.map(node => <span className={`market-node ${node.tone}`} style={{ left: node.x, top: node.y }} key={node.label}><i aria-hidden="true" />{node.label}</span>)}
        <span className="orbit-caption orbit-caption-top">TOKENIZED EQUITIES</span><span className="orbit-caption orbit-caption-bottom">LIQUIDITY · PRICE · PROOF</span>
      </div>
    </section>

    <section className="landing-motion-reel" aria-label="Market motion preview">
      <div className="motion-reel-copy"><div className="landing-eyebrow"><span className="hero-pulse" aria-hidden="true" />MARKET MOTION REEL</div><h2>See the market<br /><span>in motion.</span></h2><p>A visual preview of how identity, activity and route review come together. This is a product signal, not a fabricated price feed.</p><div className="motion-reel-meta"><span>OBSERVED FLOW</span><span>V3 / V4 ROUTES</span><span>READ-ONLY</span></div></div>
      <div className="motion-reel-screen" aria-hidden="true"><div className="reel-screen-top"><span><i />LIVE EDGE / 4663</span><small>PREVIEW MODE</small></div><div className="reel-grid" /><svg className="reel-chart" viewBox="0 0 600 220" preserveAspectRatio="none"><path className="reel-chart-shadow" d="M0 170 C70 150 78 180 125 132 S195 85 235 122 S300 175 347 100 S420 65 455 92 S520 145 600 35 L600 220 L0 220 Z" /><path className="reel-chart-line" pathLength="1" d="M0 170 C70 150 78 180 125 132 S195 85 235 122 S300 175 347 100 S420 65 455 92 S520 145 600 35" /></svg><div className="reel-scan" /><div className="reel-bars">{[36, 55, 44, 70, 48, 82, 61, 74, 52, 90, 67, 78].map((height, index) => <i style={{ height: `${height}%` }} key={index} />)}</div><div className="reel-screen-footer"><span>POOL ACTIVITY</span><strong>INDEXED</strong><span>ROUTE</span><strong>USER SELECTED</strong></div></div>
    </section>

    <section className="landing-signal-strip" aria-label="Platform capabilities">
      <span>StockTokenDesk</span><b>→</b><span>RHJ Token Universe</span><b>→</b><span>Uniswap V3 / V4</span><b>→</b><span>Wallet Review</span><b>→</b><span className="signal-live"><i aria-hidden="true" />Read-only live edge</span>
    </section>

    <section className="landing-section" id="how-it-works" aria-labelledby="how-title">
      <div className="landing-section-heading"><div><div className="landing-eyebrow">THE WORKFLOW</div><h2 id="how-title">Less noise.<br /><span>More market context.</span></h2></div><p>Most tokenized-stock interfaces start with a swap button. We start with the asset, the pool and the evidence that makes a route worth reviewing.</p></div>
      <div className="principle-grid">{principles.map(item => <article className="principle-card" key={item.index}><span className="principle-index">{item.index}</span><div><small>{item.label}</small><h3>{item.title}</h3><p>{item.detail}</p></div><span className="principle-arrow" aria-hidden="true">↗</span></article>)}</div>
    </section>

    <section className="landing-market-panel" aria-labelledby="market-panel-title">
      <div className="landing-market-copy"><div className="landing-eyebrow">A BETTER MARKET SURFACE</div><h2 id="market-panel-title">See the asset<br /><span>before the action.</span></h2><p>Company context on top. Pool discovery underneath. Quote review at the moment it matters. No invented data, no hidden route assumptions.</p><Link className="landing-text-link" href="/markets">Open the market directory <span aria-hidden="true">→</span></Link></div>
      <div className="landing-terminal" aria-label="Market workspace preview"><div className="terminal-top"><span><i aria-hidden="true" />MARKET / RBLX</span><small>READ-ONLY PREVIEW</small></div><div className="terminal-price"><div><small>POOL OBSERVATION</small><strong>RBLX / USDG</strong></div><span className="terminal-chip">V3 + V4</span></div><div className="terminal-bars" aria-hidden="true">{[32, 48, 39, 65, 52, 73, 58, 84, 68, 92, 71, 88].map((height, index) => <i style={{ height: `${height}%` }} key={index} />)}</div><div className="terminal-footer"><span>Activity coverage</span><strong>24h · indexed</strong><span>Route review</span><strong>user selected</strong></div></div>
    </section>

    <section className="landing-final-cta" aria-labelledby="final-cta-title"><div><div className="landing-eyebrow">THE NEXT MARKET IS ALREADY HERE</div><h2 id="final-cta-title">Start with one token.<br /><em>See the whole market.</em></h2></div><Link className="landing-primary" href="/markets">Enter StockTokenDesk <span aria-hidden="true">↗</span></Link></section>
    <footer className="landing-footer"><span>StockTokenDesk <small>onchain equity workspace</small></span><span>Built for clarity on Robinhood Chain · 4663</span></footer>
  </div>;
}
