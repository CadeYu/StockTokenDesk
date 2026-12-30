'use client';

import { useCallback, useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { WalletHistory, WalletReview } from '../wallet/wallet';
import { feeLabel, formatAmount, parseQuote, quoteTerms, type QuotePreview, type RouteBook, type Route, type Terms } from './quotes';
import { useRouteBook, loadQuote } from './requests';
import { PoolTape, usePoolTape } from '../pools/PoolTape';
import { SystemNotice } from '../../components/system-notice';
import './trade.css';

type Result = { quote: QuotePreview } | { error: string };
type Batch = { scope: string; terms: Terms; results: Record<string, Result> };
const errorText = (error: unknown) => error instanceof Error ? error.message : 'Request unavailable. Retry.';

function shortIdentifier(value: string): string {
  return value.length > 18 ? `${value.slice(0, 10)}…${value.slice(-8)}` : value;
}

function IdentifierValue({ value }: { value: string }) {
  return <details className="identifier-value"><summary>{shortIdentifier(value)}</summary><code>{value}</code></details>;
}

function QuoteFacts({ route, quote: q }: { route: Route; quote: QuotePreview }) {
  const groups: Array<{ title: string; facts: Array<[string, ReactNode]> }> = [
    { title: 'Transaction parameters', facts: [
      ['Pay', formatAmount(q.amountInRaw, q.tokenIn)],
      ['Expected receive', formatAmount(q.expectedOutRaw, q.tokenOut)],
      ['Minimum receive', formatAmount(q.minimumOutRaw, q.tokenOut)],
      ['Slippage', `${q.slippageBps} bps`],
    ] },
    { title: 'Pool and fee', facts: [
      ['Protocol / pool ID', <><span>{route.protocol.toUpperCase()} / </span><IdentifierValue value={route.poolId} /></>],
      ['Pool fee', feeLabel(route)],
      ['Network fee', 'Unknown'],
      ['Price impact', 'Unknown'],
      ['Source / quoter', <><span>Uniswap {route.protocol} / </span><IdentifierValue value={route.quoter} /></>],
    ] },
    { title: 'Chain observation', facts: [
      ['Chain', q.chainId],
      ['Block', q.blockNumber],
      ['Block hash', <IdentifierValue value={q.blockHash} />],
      ['Observed at', q.observedAt],
      ['Expiry', 'Not supplied'],
    ] },
  ];
  return <div className="quote-facts">{groups.map(group => <section key={group.title} aria-labelledby={`quote-facts-${group.title.toLowerCase().replaceAll(' ', '-')}`}>
    <h4 id={`quote-facts-${group.title.toLowerCase().replaceAll(' ', '-')}`}>{group.title}</h4>
    <dl>{group.facts.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}</dl>
  </section>)}</div>;
}

function Review({ book, route, quote, terms }: {book: RouteBook; route: Route; quote: QuotePreview; terms: Terms}) {
  const panel = useRef<HTMLElement>(null);
  useEffect(() => { panel.current?.focus(); }, []);
  const validate = useCallback((fresh: unknown) => {
    parseQuote(fresh, book, route, terms);
    return true;
  }, [book, route, terms]);
  const walletEnabled = route.executionReviewed === true && (book.localFork || book.mainnetExecution);
  const mode = !walletEnabled ? 'read-only' : book.localFork ? 'local fork' : 'mainnet';
  return <section id="trade-review" ref={panel} aria-label="Quote review" tabIndex={-1}>
    <h3>{quote.direction === 'BUY' ? 'Buy' : 'Sell'} {book.stock.symbol} / {mode} review</h3>
    <QuoteFacts route={route} quote={quote} />
    {walletEnabled ? <WalletReview selection={quote} validate={validate}
      localFork={book.localFork} mainnetExecution={book.mainnetExecution} /> : <p>Read-only preview. Wallet execution is not enabled for this pool.</p>}
  </section>;
}

function QuoteForm({ book }: { book: RouteBook }) {
  const [direction, setDirection] = useState<Terms['direction']>('BUY');
  const [amount, setAmount] = useState('');
  const [slippage, setSlippage] = useState('');
  const [error, setError] = useState('');
  const [batch, setBatch] = useState<Batch | null>(null);
  const [selected, setSelected] = useState('');
  const [review, setReview] = useState(0);
  const reviewId = useRef(0);
  const request = useRef<AbortController | null>(null);
  const tape = usePoolTape(book);
  const targets = tape.routes.filter(route => route.quoteSupported !== false);
  const scope = targets.map(route => route.poolId).join('/');
  const currentBatch = batch?.scope === scope ? batch : null;
  useEffect(() => () => request.current?.abort(), []);

  function invalidate() {
    request.current?.abort();
    setBatch(null);
    setError('');
    setReview(0);
  }
  function submit(event: FormEvent) {
    event.preventDefault();
    invalidate();
    let terms: Terms;
    try { terms = quoteTerms(book, direction, amount, slippage); }
    catch (error) { setError(errorText(error)); return; }
    const controller = new AbortController();
    request.current = controller;
    setBatch({ scope, terms, results: {} });
    for (const route of targets) {
      void loadQuote(book, route, terms, controller.signal)
        .then((quote): Result => ({ quote }), (error): Result => ({ error: errorText(error) }))
        .then(result => {
          if (controller.signal.aborted) return;
          setBatch(current => current?.terms === terms ? { scope, terms, results: { ...current.results, [route.poolId]: result } } : current);
        });
    }
  }
  const rows = tape.routes.map(route => {
    const result = currentBatch?.results[route.poolId];
    return { route, quote: result && 'quote' in result ? result.quote : null };
  });
  const valid = rows.filter(row => row.quote !== null);
  const complete = currentBatch && Object.keys(currentBatch.results).length === targets.length;
  const blocks = new Set(valid.map(({ quote }) => `${quote!.blockNumber}/${quote!.blockHash.toLowerCase()}`));
  const comparable = complete && valid.length > 1 && blocks.size === 1;
  const bestOutput = comparable ? valid.reduce((best, { quote }) => {
    const amount = BigInt(quote!.expectedOutRaw);
    return amount > best ? amount : best;
  }, 0n) : null;
  const choice = rows.find(row => row.route.poolId === selected);
  const status = !currentBatch ? error || 'Enter an amount and slippage, then request quotes.' : !complete ? 'Requesting pool quotes...' :
    `${valid.length} of ${targets.length} pools quoted on this page.` + (blocks.size > 1 ? ' Different blocks; outputs are not ranked.' : comparable ? ' Compared at the same block. Best output is marked.' : '');
  return <><h2>Compare pool quotes</h2>
    <form id="trade-form" onSubmit={submit}>
      <label>Direction<select id="trade-direction" value={direction} onChange={e => { invalidate(); setDirection(e.target.value === 'SELL' ? 'SELL' : 'BUY'); }}>
        <option value="BUY">Buy</option><option value="SELL">Sell</option></select></label>
      <label>Pay ({direction === 'BUY' ? book.settlement.symbol : book.stock.symbol})<input id="trade-amount" inputMode="decimal" maxLength={340}
        required autoComplete="off" value={amount} onChange={e => { invalidate(); setAmount(e.target.value); }} /></label>
      <label>Slippage (bps)<input id="trade-slippage" inputMode="numeric" maxLength={4} required autoComplete="off" value={slippage}
        onChange={e => { invalidate(); setSlippage(e.target.value); }} /></label>
      <button id="trade-refresh" type="submit" disabled={!targets.length}>{request.current ? 'Refresh quotes' : 'Get quotes'}</button>
    </form>
    <div id="trade-status"><SystemNotice role="status" tone={error ? 'error' : currentBatch && !complete ? 'syncing' : currentBatch ? 'syncing' : 'loading'}
      title={error ? 'Quote request needs attention' : currentBatch && !complete ? 'Requesting quotes' : currentBatch ? 'Quotes ready' : 'Awaiting quote'}>{status}</SystemNotice></div><PoolTape trade tape={tape} selected={selected} onViewChange={invalidate} action={route => {
      const result = currentBatch?.results[route.poolId];
      const quote = result && 'quote' in result ? result.quote : undefined;
      return <><label><input type="radio" id={`trade-pool-${route.protocol}-${route.poolId.toLowerCase()}`} name="trade-pool" value={route.poolId}
        aria-label={`${route.protocol.toUpperCase()} / ${route.poolId}`} disabled={!quote} checked={selected === route.poolId}
        onChange={() => { setReview(0); setSelected(route.poolId); }} />Select pool</label>
        {route.quoteSupported === false ? <small>Observe only</small> : <p>{quote ? `Expected receive: ${formatAmount(quote.expectedOutRaw, quote.tokenOut)}` : result && 'error' in result ? result.error : currentBatch ? 'Requesting quote...' : 'Awaiting quote'}</p>}
        {quote && bestOutput !== null && BigInt(quote.expectedOutRaw) === bestOutput && <strong>Best comparable quote on this page</strong>}
        {quote && <details><summary>Quote details</summary><QuoteFacts route={route} quote={quote} /></details>}</>;
    }} /><button type="button" id="trade-review-button" disabled={!choice?.quote} onClick={() => setReview(++reviewId.current)}>Review quote</button>
    {review > 0 && choice?.quote && currentBatch && <Review key={review} book={book} route={choice.route} quote={choice.quote} terms={currentBatch.terms} />}
  </>;
}

export function Trade({ chainId, address, symbol }: {chainId: string; address: string; symbol: string}) {
  const query = useRouteBook(chainId, address);
  return <><section id="trade-panel" aria-label={`${symbol} pool quotes`}>
    {query.isPending ? <SystemNotice role="status" tone="loading" title="Loading quote routes">Loading quote routes...</SystemNotice> : query.isError ? <SystemNotice role="alert" tone="error" title="Quote routes unavailable" action={<button id="trade-retry" onClick={() => void query.refetch()}>Retry quote routes</button>}>{query.error.message}</SystemNotice> :
      query.data ? <QuoteForm key={`${chainId}/${address.toLowerCase()}/${query.dataUpdatedAt}`} book={query.data} /> : <SystemNotice role="status" tone="empty" title="No supported routes">No supported quote routes for this token.</SystemNotice>}
  </section>{query.data && (query.data.localFork || query.data.mainnetExecution) && query.data.routes.some(route => route.executionReviewed) && <WalletHistory />}</>;
}
