'use client';

import { useCallback, useEffect, useLayoutEffect, useRef, useState, type FormEvent } from 'react';
import { WalletHistory, WalletReview } from '../wallet/wallet';
import { formatAmount, parseQuote, quoteTerms, type QuotePreview, type RouteBook, type Route, type Terms } from './quotes';
import { useRouteBook, loadQuote } from './requests';
import './trade.css';

type Result = { quote: QuotePreview } | { error: string };
type Batch = { terms: Terms; results: Record<string, Result> };
const errorText = (error: unknown) => error instanceof Error ? error.message : 'Request unavailable. Retry.';

function QuoteFacts({ route, quote: q }: { route: Route; quote: QuotePreview }) {
  const facts = {
    'Protocol / pool ID': `${route.protocol.toUpperCase()} / ${route.poolId}`, Chain: q.chainId,
    Pay: formatAmount(q.amountInRaw, q.tokenIn), 'Expected receive': formatAmount(q.expectedOutRaw, q.tokenOut),
    'Minimum receive': formatAmount(q.minimumOutRaw, q.tokenOut), Slippage: `${q.slippageBps} bps`,
    'Pool fee': `${route.feePips / 10000}%`, 'Network fee': 'Unknown', 'Price impact': 'Unknown',
    'Source / quoter': `Uniswap ${route.protocol} / ${route.quoter}`, Block: q.blockNumber, 'Block hash': q.blockHash,
    'Observed at': q.observedAt, Expiry: 'Not supplied'
  };
  return <dl>{Object.entries(facts).map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}</dl>;
}

function Review({ book, route, quote, terms }: {book: RouteBook; route: Route; quote: QuotePreview; terms: Terms}) {
  const panel = useRef<HTMLElement>(null);
  useEffect(() => { panel.current?.focus(); }, []);
  const validate = useCallback((fresh: unknown) => {
    parseQuote(fresh, book, route, terms);
    return true;
  }, [book, route, terms]);
  const mode = book.localFork ? 'local fork' : book.mainnetExecution ? 'mainnet' : 'read-only';
  return <section id="trade-review" ref={panel} aria-label="Quote review" tabIndex={-1}>
    <h3>{quote.direction === 'BUY' ? 'Buy' : 'Sell'} {book.stock.symbol} / {mode} review</h3>
    <QuoteFacts route={route} quote={quote} />
    <WalletReview selection={quote} validate={validate}
      localFork={book.localFork} mainnetExecution={book.mainnetExecution} />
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
  const list = useRef<HTMLFieldSetElement>(null);
  const poolFocus = useRef<HTMLElement | null>(null);
  useEffect(() => () => request.current?.abort(), []);
  useLayoutEffect(() => {
    if (document.activeElement === document.body && poolFocus.current?.isConnected) {
      poolFocus.current.focus({ preventScroll: true });
    }
    poolFocus.current = null;
  }, [batch]);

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
    setBatch({ terms, results: {} });
    for (const route of book.routes) {
      void loadQuote(book, route, terms, controller.signal)
        .then((quote): Result => ({ quote }), (error): Result => ({ error: errorText(error) }))
        .then(result => {
          if (controller.signal.aborted) return;
          const focused = document.activeElement;
          poolFocus.current = focused instanceof HTMLElement && list.current?.contains(focused) ? focused : null;
          setBatch(current => current?.terms === terms ? { terms, results: { ...current.results, [route.poolId]: result } } : current);
        });
    }
  }
  const rows = book.routes.map(route => {
    const result = batch?.results[route.poolId];
    return { route, quote: result && 'quote' in result ? result.quote : null, error: result && 'error' in result ? result.error : null };
  });
  const valid = rows.filter(row => row.quote !== null);
  const complete = batch && Object.keys(batch.results).length === rows.length;
  const blocks = new Set(valid.map(({ quote }) => `${quote!.blockNumber}/${quote!.blockHash.toLowerCase()}`));
  const rank = complete && valid.length > 1 && blocks.size === 1;
  if (rank) rows.sort((a, b) => {
    if (!a.quote || !b.quote) return Number(Boolean(b.quote)) - Number(Boolean(a.quote));
    const x = BigInt(a.quote.expectedOutRaw), y = BigInt(b.quote.expectedOutRaw);
    return x < y ? 1 : x > y ? -1 : 0;
  });
  const choice = rows.find(row => row.route.poolId === selected);
  const status = !batch ? error || 'Enter an amount and slippage, then request quotes.' : !complete ? 'Requesting pool quotes...' :
    `${valid.length} of ${rows.length} pools quoted.` + (blocks.size > 1 ? ' Different blocks; outputs are not ranked.' : rank ? ' Ranked by expected receive at the same block.' : '');
  return <><h2>Compare pool quotes</h2>
    <form id="trade-form" onSubmit={submit}>
      <label>Direction<select id="trade-direction" value={direction} onChange={e => { invalidate(); setDirection(e.target.value === 'SELL' ? 'SELL' : 'BUY'); }}>
        <option value="BUY">Buy</option><option value="SELL">Sell</option></select></label>
      <label>Pay ({direction === 'BUY' ? book.settlement.symbol : book.stock.symbol})<input id="trade-amount" inputMode="decimal" maxLength={340}
        required autoComplete="off" value={amount} onChange={e => { invalidate(); setAmount(e.target.value); }} /></label>
      <label>Slippage (bps)<input id="trade-slippage" inputMode="numeric" maxLength={4} required autoComplete="off" value={slippage}
        onChange={e => { invalidate(); setSlippage(e.target.value); }} /></label>
      <button id="trade-refresh" type="submit">{request.current ? 'Refresh quotes' : 'Get quotes'}</button>
    </form>
    <p id="trade-status" role="status">{status}</p><fieldset id="trade-routes" ref={list}><legend>Choose a pool</legend>
    {rows.map(({ route, quote, error }) => <div key={route.poolId} className="trade-route">
      <label><input type="radio" id={`trade-pool-${route.protocol}-${route.poolId.toLowerCase()}`} name="trade-pool" value={route.poolId}
        disabled={!quote} checked={selected === route.poolId} onChange={() => { setReview(0); setSelected(route.poolId); }} />
        {route.protocol.toUpperCase()} / {route.poolId}</label>
      <small>Pool fee {route.feePips / 10000}%</small>
      <p>{quote ? `Expected receive: ${formatAmount(quote.expectedOutRaw, quote.tokenOut)}` : error || (batch ? 'Requesting quote...' : 'Awaiting quote')}</p>
      {quote && <details><summary>Quote details</summary><QuoteFacts route={route} quote={quote} /></details>}
    </div>)}
    </fieldset><button type="button" id="trade-review-button" disabled={!choice?.quote} onClick={() => setReview(++reviewId.current)}>Review quote</button>
    {review > 0 && choice?.quote && batch && <Review key={review} book={book} route={choice.route} quote={choice.quote} terms={batch.terms} />}
  </>;
}

export function Trade({ chainId, address, symbol }: {chainId: string; address: string; symbol: string}) {
  const query = useRouteBook(chainId, address);
  return <><section id="trade-panel" aria-label={`${symbol} pool quotes`}>
    {query.isPending ? <p role="status">Loading quote routes...</p> : query.isError ? <p role="alert">{query.error.message} <button id="trade-retry" onClick={() => void query.refetch()}>Retry quote routes</button></p> :
      query.data ? <QuoteForm key={`${chainId}/${address.toLowerCase()}/${query.dataUpdatedAt}`} book={query.data} /> : <p>No supported quote routes for this token.</p>}
  </section><WalletHistory /></>;
}
