const tickerItems = [
  { symbol: 'AAPL', context: 'ASSET CONTEXT', tone: 'ticker-blue' },
  { symbol: 'RBLX', context: 'POOL OBSERVED', tone: 'ticker-mint' },
  { symbol: 'TTWO', context: 'ROUTE REVIEW', tone: 'ticker-violet' },
  { symbol: 'USDG', context: 'SETTLEMENT', tone: 'ticker-gold' },
  { symbol: 'MSFT', context: 'RHJ UNIVERSE', tone: 'ticker-blue' },
  { symbol: 'NVDA', context: 'RHJ UNIVERSE', tone: 'ticker-mint' },
  { symbol: 'AMAT', context: 'ASSET CONTEXT', tone: 'ticker-violet' },
];

export function MarketTicker() {
  const items = [...tickerItems, ...tickerItems];
  return <div className="market-ticker" aria-label="Market asset ticker">
    <div className="market-ticker-viewport">
      <div className="market-ticker-track">{items.map((item, index) => <span className="ticker-item" key={`${item.symbol}-${index}`}>
        <i className={item.tone} aria-hidden="true" /><strong>{item.symbol}</strong><small>{item.context}</small><b aria-hidden="true">·</b>
      </span>)}</div>
    </div>
    <span className="ticker-edge">READ-ONLY STREAM</span>
  </div>;
}
