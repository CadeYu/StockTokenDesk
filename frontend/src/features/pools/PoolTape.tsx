'use client';
import { useMemo, useState, type PointerEvent, type ReactNode } from 'react';
import { useQuery } from '@tanstack/react-query';
import { feeLabel, type Route, type RouteBook } from '../trade/quotes';
import { readActivity, usdg, type TapeWindow } from './activity';
import { SystemNotice } from '../../components/system-notice';
import './tape.css';

const pageSize = 8;
type Filter = 'All' | 'V3' | 'V4';
export function usePoolTape(book: RouteBook) {
  const [window, setWindow] = useState<TapeWindow>('24h');
  const [protocol, setProtocol] = useState<Filter>('All');
  const [expanded, setExpanded] = useState(false);
  const [offset, setOffset] = useState(0);
  const query = useQuery({ queryKey: ['pool-activity', book.chainId, book.stock.address.toLowerCase(), window],
    queryFn: ({ signal }) => readActivity(book, window, signal), refetchOnWindowFocus: true,
    refetchInterval: queryState => queryState.state.data?.source === 'RPC_INDEXER' ? 30_000 : false });
  const activity = query.isError ? undefined : query.data;
  const { primary, other, peak, topVolume } = useMemo(() => {
    const primary: Route[] = [], other: Route[] = [];
    let peak = 0n, topVolume = 0n;
    for (const route of book.routes) {
      if (protocol !== 'All' && protocol !== route.protocol.toUpperCase()) continue;
      const row = activity?.series.get(route.poolId.toLowerCase());
      if (row && row.peak > peak) peak = row.peak;
      if (row && row.observed > topVolume) topVolume = row.observed;
      const active = row && (row.count > 0n || row.observed > 0n);
      // Legacy books contained only explicitly configured quote routes.
      (active || route.executionReviewed || route.quoteSupported === undefined ? primary : other).push(route);
    }
    const observed = (route: Route) => activity?.series.get(route.poolId.toLowerCase())?.observed ?? 0n;
    primary.sort((a, b) => observed(a) > observed(b) ? -1 : observed(b) > observed(a) ? 1 : 0);
    return { primary, other, peak, topVolume };
  }, [book.routes, activity, protocol]);
  const count = primary.length + (expanded ? other.length : 0);
  const page = Math.min(offset, Math.max(0, Math.ceil(count / pageSize) - 1));
  const start = page * pageSize;
  const routes = primary.slice(start, start + pageSize);
  if (expanded && routes.length < pageSize) routes.push(...other.slice(Math.max(0, start - primary.length), Math.max(0, start + pageSize - primary.length)));
  return { inventory: book.inventory, window, protocol, expanded, page, count, pageSize, hidden: other.length, routes, peak, topVolume, query, activity,
    setPage: setOffset, setWindow: (w: TapeWindow) => { setOffset(0); setWindow(w); },
    setProtocol: (f: Filter) => { setOffset(0); setProtocol(f); }, toggle: () => { setExpanded(!expanded); setOffset(0); } };
}

type Props = { tape: ReturnType<typeof usePoolTape>; selected: string; trade?: boolean;
  action: (route: Route) => ReactNode; onViewChange?: () => void };
export function PoolTape({ tape, selected, trade, action, onViewChange }: Props) {
  const [cursor, setCursor] = useState<number | null>(null);
  const { activity, routes: rows } = tape;
  const size = activity?.coverage.length ?? 0;
  const bucket = Math.min(cursor ?? Math.max(0, activity?.coverage.lastIndexOf(true) ?? 0), Math.max(0, size - 1));
  const instant = (i: number) => new Date(Math.min(Date.parse(activity!.endTime), Date.parse(activity!.startTime) + i * activity!.bucketSeconds * 1000)).toISOString();
  const change = (update: () => void) => { onViewChange?.(); setCursor(null); update(); };
  return <section className="pool-tape" aria-label="Pool activity tape">
    <small>MARKET TAPE / OBSERVED SWAPS</small><h3>Where trading happened</h3>
    <div className="tape-tools"><div role="group" aria-label="Activity window">{(['24h', '7d'] as const).map(w => <button key={w} type="button" aria-pressed={tape.window === w} onClick={() => change(() => tape.setWindow(w))}>{w}</button>)}</div>
      <div role="group" aria-label="Protocol filter">{(['All', 'V3', 'V4'] as const).map(f => <button key={f} type="button" aria-pressed={tape.protocol === f} onClick={() => change(() => tape.setProtocol(f))}>{f}</button>)}</div></div>
    <SystemNotice role="status" tone={tape.query.isError ? 'error' : activity?.status === 'STALE' ? 'syncing' : activity ? 'syncing' : 'loading'}
      title={tape.query.isError ? 'Activity unavailable' : activity?.status === 'STALE' ? 'Activity is stale' : activity ? 'Activity indexed' : 'Loading activity'}
      dataActivitySource={activity?.source ?? 'UNKNOWN'}
      action={<button type="button" disabled={tape.query.isFetching} onClick={() => void tape.query.refetch()}>{tape.query.isError ? 'Retry activity' : activity?.source === 'RPC_INDEXER' ? 'Refresh activity' : 'Reload snapshot'}</button>}>
      {activity ? <>{activity.covered === size ? 'Complete coverage' : activity.covered ? 'Partial coverage' : 'Coverage unknown'} · {activity.covered}/{size} buckets covered.
        {' '}Source: <strong>{activity.source}</strong> · Status: <strong data-activity-status={activity.status}>{activity.status}</strong>.
        {' '}Indexed window: <time dateTime={activity.startTime}>{activity.startTime}</time> to <time dateTime={activity.endTime}>{activity.endTime}</time>.
        {' '}{activity.freshnessBasis === 'LATEST_SWAP' ? 'Latest observed swap' : activity.freshnessBasis === 'STATIC_SNAPSHOT' ? 'Snapshot captured at' : 'Coverage indexed through'}: <time dateTime={activity.lastIndexedAt}>{activity.lastIndexedAt}</time>.
        {' '}Last sync: <time dateTime={activity.lastSyncedAt}>{activity.lastSyncedAt}</time>. Latest covered bucket ends: {activity.covered ? instant(activity.coverage.lastIndexOf(true) + 1) : 'unknown'}.{' '}Indexed through block: {activity.indexedThroughBlock === '0' ? 'unknown' : activity.indexedThroughBlock}.
        {activity.freshnessBasis === 'LATEST_SWAP' && <><br /><small className="tape-freshness-note">The index head timestamp is unavailable; freshness is anchored to the latest observed Swap.</small></>}
        {activity.status === 'STALE' && <><br /><strong className="tape-stale">This data is stale. It does not cover the latest completed UTC-hour window.</strong></>}
        {activity.source === 'RPC_INDEXER' && <><br /><small className="tape-live-note">Live indexed source. Completed UTC-hour buckets refresh automatically every 30 seconds while this page is open.</small></>}</>
        : tape.query.isError ? `Activity unavailable. Coverage and freshness unknown. ${tape.query.error.message}` : 'Loading activity. Coverage and freshness unknown.'}
    </SystemNotice>
    {tape.inventory && <small>Pool inventory through block {tape.inventory.cutoffBlock} · <time dateTime={tape.inventory.cutoffTime}>{tape.inventory.cutoffTime}</time></small>}
    <div className="tape-axis"><b>Pool / fee</b><div>USDG volume · UTC{activity && <span className="tape-ticks" aria-hidden="true">{[0, Math.floor(size / 2), size].map(i => <time key={i} dateTime={instant(i)}>{instant(i).slice(tape.window === '24h' ? 11 : 5, tape.window === '24h' ? 16 : 10)}</time>)}</span>}</div><b>Observed volume</b><b>{trade ? 'Order preview' : 'Research pool'}</b></div>
    <fieldset id={trade ? 'trade-routes' : undefined}><legend>{trade ? 'Choose a pool' : 'Pools in this window'}</legend>
    {rows.map(route => {
      const row = activity?.series.get(route.poolId.toLowerCase());
      const focused = activity?.coverage[bucket] ? `${usdg(row?.volume[bucket] ?? 0n)} / ${row?.swaps[bucket] ?? 0} swaps` : 'Coverage gap';
      const point = (e: PointerEvent<HTMLDivElement>) => {
        const rect = e.currentTarget.getBoundingClientRect();
        setCursor(Math.min(size - 1, Math.max(0, Math.floor((e.clientX - rect.left) / rect.width * size))));
      };
      return <div key={route.poolId} className={`tape-row ${trade ? 'trade-route' : ''}`} data-selected={selected === route.poolId}>
        <div><strong>{route.protocol.toUpperCase()} · {feeLabel(route)}</strong><details className="tape-identity"><summary aria-label={`Pool identity ${route.poolId}`}>{route.poolId.slice(0, 6)}…{route.poolId.slice(-6)}</summary><small>{route.poolId}</small></details></div>
        {activity ? <div className="tape-series"><div className="tape-chart" data-dense={size > 24} role="slider" tabIndex={0} aria-label={`${route.protocol.toUpperCase()} ${route.poolId} activity bucket`} aria-valuemin={1} aria-valuemax={size} aria-valuenow={bucket + 1} aria-valuetext={`${instant(bucket)}: ${focused}`}
          onPointerMove={point} onPointerDown={point}
          onKeyDown={e => { if (e.key === 'ArrowRight' || e.key === 'ArrowLeft') { e.preventDefault(); setCursor(Math.max(0, Math.min(size - 1, bucket + (e.key === 'ArrowRight' ? 1 : -1)))); } }}>
          {activity.coverage.map((covered, i) => <i key={i} data-gap={!covered} data-cursor={bucket === i} style={{ height: covered ? `${Math.max(2, Number((row?.volume[i] ?? 0n) * 100n / (tape.peak || 1n)))}%` : '100%' }} />)}</div><small>{focused}</small></div> : <small>Activity unknown</small>}
        <div>{activity?.covered ? <><strong>{usdg(row?.observed ?? 0n)}</strong><small>{row?.count.toString() ?? '0'} observed swaps · {activity.covered === size ? 'Complete' : 'Partial'}</small>
          {row && row.observed > 0n && row.observed === tape.topVolume && <small>Highest observed volume</small>}</> : 'Volume unknown'}</div>
        <div>{action(route)}</div>
      </div>;
    })}</fieldset>
    {!rows.length && <p>No active or reviewed pools in this view.</p>}
    <div className="tape-tools">{tape.hidden > 0 && <button type="button" aria-expanded={tape.expanded} onClick={() => change(tape.toggle)}>{tape.expanded ? 'Hide quiet / unknown' : 'Show quiet / unknown'} ({tape.hidden})</button>}
      {tape.count > tape.pageSize && <><button type="button" disabled={!tape.page} onClick={() => change(() => tape.setPage(tape.page - 1))}>Previous pools</button><span>Page {tape.page + 1} of {Math.ceil(tape.count / tape.pageSize)}</span><button type="button" disabled={(tape.page + 1) * tape.pageSize >= tape.count} onClick={() => change(() => tape.setPage(tape.page + 1))}>Next pools</button></>}</div>
    {activity && <p className="tape-note">Inspecting {instant(bucket)} · Shared USDG volume scale · Hatching indicates missing coverage. Use left and right arrows on a chart.</p>}
  </section>;
}
