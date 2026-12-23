'use client';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { useQuery } from '@tanstack/react-query';
import { readEvents, readReplay, type Book, type Filing, type Replay } from './api';
import { bounds, terms, wallTime, type Side } from './time';
import { Comparison, ReplayResult, type WindowRow } from './results';
import { useRouteBook } from '../trade/requests';
import { PoolTape, usePoolTape } from '../pools/PoolTape';
import './lp.css';

interface Props { chainId: string; address: string; symbol: string }
export function LpAnalysis({chainId, address, symbol}: Props) {
  const book = useRouteBook(chainId, address);
  return <section id="lp-panel" aria-label={`${symbol} LP analysis`}><h2>Read-only LP analysis</h2>
    {book.isPending && <p role="status">Loading pools...</p>}
    {book.isError && <p role="alert">{book.error.message} <button onClick={() => book.refetch()}>Retry quote routes</button></p>}
    {book.isSuccess && (book.data ? <AnalysisForm key={`${chainId}/${address}`} book={book.data}/> : <p>No V3 pool is configured for LP analysis for this token.</p>)}
  </section>;
}
function AnalysisForm({book}: {book: Book}) {
  const events = useQuery({queryKey: ['lp-events', book.chainId, book.stock.address], queryFn: ({signal}) => readEvents(book, signal), refetchOnWindowFocus: false});
  const tape = usePoolTape(book);
  const pools = tape.routes.filter(route => route.protocol === 'v3');
  const [pool, setPool] = useState('');
  const selected = book.routes.find(route => route.poolId === pool);
  const options = selected && !pools.includes(selected) ? [selected, ...pools] : pools;
  const [zone, setZone] = useState('America/New_York');
  const [from, setFrom] = useState(''), [to, setTo] = useState('');
  const [filingId, setFilingId] = useState(''), [side, setSide] = useState<Side>('before');
  const filing = events.data?.find(item => item.id === filingId);
  const [status, setStatus] = useState('');
  const [replay, setReplay] = useState<Replay>();
  const [rows, setRows] = useState<WindowRow[]>();
  const request = useRef<AbortController | null>(null);
  const form = useRef<HTMLFormElement>(null);
  useEffect(() => () => request.current?.abort(), []);
  function clear() {
    request.current?.abort();
    setReplay(undefined); setRows(undefined); setStatus('');
    form.current?.querySelectorAll('input').forEach(input => input.setCustomValidity(''));
  }
  function detach() { setFilingId(''); setSide('before'); }
  function applyEvent(item: Filing | undefined, nextSide: Side) {
    if (!item) { detach(); return; }
    setFilingId(item.id); setSide(nextSide); setZone('UTC');
    const window = bounds(item, nextSide);
    setFrom(window.fromTime.slice(0, 19)); setTo(window.toTime.slice(0, 19));
  }
  function preset(hours: number) {
    clear(); detach();
    const end = Math.floor(Date.now() / 1000) * 1000;
    setFrom(wallTime(end - hours * 3600000, zone)); setTo(wallTime(end, zone));
  }
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); clear();
    const query = terms(event.currentTarget, zone);
    if (!query || !selected || selected.protocol !== 'v3') return;
    const {signal} = request.current = new AbortController();
    const load = (q: URLSearchParams) => readReplay(book, pool, q, signal);
    if ((event.nativeEvent as SubmitEvent).submitter?.id === 'lp-compare' && filing) {
      const windows = (['before', 'after'] as const).map(side => ({side, ...bounds(filing, side)}));
      setRows(windows); setStatus('Loading event window comparison...');
      await Promise.all(windows.map(async window => {
        const q = new URLSearchParams(query);
        q.set('fromTime', window.fromTime); q.set('toTime', window.toTime);
        let result: Pick<WindowRow, 'error' | 'replay'>;
        try { result = {replay: await load(q)}; }
        catch (error) { result = {error: `Window totals unavailable. ${message(error)} Check the window and retry the analysis.`}; }
        if (!signal.aborted) setRows(current => current?.map(row => row.side === window.side ? {...row, ...result} : row));
      }));
      if (!signal.aborted) setStatus('Event window comparison ready.');
      return;
    }
    setStatus('Loading range analysis...');
    try {
      const result = await load(query);
      if (!signal.aborted) { setReplay(result); setStatus(''); }
    } catch (error) { if (!signal.aborted) setStatus(`Range analysis unavailable. ${message(error)} Check the window and retry the analysis.`); }
  }
  const unit = `${book.settlement.symbol} / ${book.stock.symbol}`;
  return <><PoolTape tape={tape} selected={pool} action={route => route.protocol === 'v3' ? <button type="button" aria-pressed={pool === route.poolId}
    aria-label={`Analyze V3 ${route.poolId}`} onClick={() => { clear(); setPool(route.poolId); }}>{pool === route.poolId ? 'Selected for analysis' : 'Select for analysis'}</button> : <small>Observe only · V3 range analysis required</small>} />
    {!book.routes.some(route => route.protocol === 'v3') ? <p>No V3 pool is configured for LP analysis for this token.</p> : <form id="lp-form" ref={form} onChange={clear} onSubmit={submit}>
    <label>V3 pool for analysis<select required id="lp-pool" value={pool} onChange={e => setPool(e.target.value)}><option value="">Select a V3 pool</option>{options.map(p => <option key={p.poolId} value={p.poolId}>{p.poolId} ({p.feePips / 10000}%)</option>)}</select></label>
    <fieldset><legend>Market event</legend><label>SEC EDGAR filing<select id="lp-event" value={filingId} disabled={!events.data?.length} onChange={e => applyEvent(events.data?.find(item => item.id === e.target.value), side)}>
      <option value="">Custom window</option>{events.data?.map(item => <option key={item.id} value={item.id}>{item.title}</option>)}
    </select></label>
    <p id="lp-events-status" role="status">{events.isPending ? 'Loading market events...' : events.isError ? `Market events unavailable. ${events.error.message} Retry events or enter a time window.` : !events.data?.length ? 'No confirmed filing events for this token.' : ''}</p>
    {events.isError && <button type="button" onClick={() => events.refetch()}>Retry events</button>}
    {filing && <><p>Confirmed acceptance time (UTC) <time id="lp-event-time" dateTime={filing.occurredAt}>{wallTime(Date.parse(filing.occurredAt), 'UTC').replace('T', ' ')}</time> · <a id="lp-event-source" href={filing.sourceUrl} target="_blank" rel="noopener noreferrer">SEC EDGAR filing</a></p>
      <label>Observation window<select id="lp-event-window" value={side} onChange={e => applyEvent(filing, e.target.value as Side)}><option value="before">5 minutes before acceptance</option><option value="after">5 minutes after (including acceptance)</option></select></label></>}
    </fieldset>
    <label>Start date and time<input id="lp-from-time" name="fromTime" type="datetime-local" step="1" required value={from} onChange={e => { detach(); setFrom(e.target.value); }}/></label>
    <label>End date and time<input id="lp-to-time" name="toTime" type="datetime-local" step="1" required value={to} onChange={e => { detach(); setTo(e.target.value); }}/></label>
    <label>Time zone<select id="lp-timezone" value={zone} onChange={e => { detach(); setZone(e.target.value); }}>{['UTC', 'America/New_York', 'Asia/Kuala_Lumpur'].map(z => <option key={z}>{z}</option>)}</select></label>
    <div id="lp-presets" role="group" aria-label="Window ending now">Last {[[1, '1h'], [4, '4h'], [24, '1d'], [168, '7d']].map(([hours, label]) => <button key={hours} type="button" onClick={() => preset(Number(hours))}>{label}</button>)}</div>
    {['Lower', 'Upper'].map(label => <label key={label}>{label} price ({unit})<input id={`lp-${label.toLowerCase()}`} name={label.toLowerCase()} aria-describedby="lp-price-help" inputMode="decimal" required/></label>)}
    <p id="lp-price-help">These bounds classify swap execution prices as inside or outside your research range.</p>
    <button id="lp-submit" type="submit">Analyze range</button> {filing && <button id="lp-compare" type="submit">Compare before and after</button>}
  </form>}
  <div id="lp-result" role="region" aria-label="Range analysis results" aria-live="polite">
    {replay ? <ReplayResult replay={replay} book={book} event={!!filing}/> : <p role="status">{status}</p>}
    {rows && filing && <Comparison rows={rows} title={filing.title} book={book}/>}
  </div></>;
}
function message(error: unknown) { return error instanceof Error ? error.message : 'Request failed.'; }
