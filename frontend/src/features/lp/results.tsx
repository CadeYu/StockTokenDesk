import { Fragment } from 'react';
import { amount, coverageLabels, magnitude, total, type Book, type Replay } from './api';
import type { Side } from './time';

export function ReplayResult({ replay, book, event }: { replay: Replay; book: Book; event: boolean }) {
  const { analysis: a } = replay;
  const complete = a.coverage === 'COMPLETE';
  return <>
    <p id="lp-time-summary">Normalized UTC: {replay.normalizedFromTime} to {replay.normalizedToTime}. {replay.resolvedFromBlock === null ? 'Resolved blocks unavailable.' : `Resolved blocks: ${replay.resolvedFromBlock} to ${replay.resolvedToBlock}.`}</p>
    <p role="status">{coverageLabels[a.coverage]} {complete ? `Inside range: ${a.insideCount}. Outside range: ${a.outsideCount}. Unclassified: ${a.unclassifiedCount}.${total(a) === 0n ? ' No swaps in this window.' : ''}` : 'Window totals unavailable.'}</p>
    {complete && event && <p id="lp-event-sample">Event window sample size: {String(total(a))} swaps.</p>}
    <div id="lp-swaps">{a.gaps.map(gap => <p key={`${gap.from}/${gap.to}`}>Coverage gap: blocks {gap.from} to {gap.to}.</p>)}
      {(complete || a.coverage === 'PARTIAL') && a.swaps.map(swap => <dl key={`${swap.transactionHash}/${swap.logIndex}`}>
        <dt>Execution price</dt><dd>{swap.inRange === null ? 'Unavailable (zero or same-sign amounts)' : `${swap.executionPrice} ${book.settlement.symbol} / ${book.stock.symbol}`}</dd>
        <dt>Range</dt><dd>{swap.inRange === null ? 'Unclassified' : swap.inRange ? 'Inside range' : 'Outside range'}</dd>
        {(['stock', 'settlement'] as const).map(role => {
          const raw = swap[`${role}AmountRaw`];
          return <Fragment key={role}><dt>{BigInt(raw) > 0n ? 'Pool received' : BigInt(raw) < 0n ? 'Pool paid' : 'No transfer'}</dt><dd>{amount(magnitude(raw), book[role])}</dd></Fragment>;
        })}
        <dt>Block</dt><dd>{swap.height}</dd><dt>Transaction hash</dt><dd>{swap.transactionHash}</dd><dt>Log index</dt><dd>{swap.logIndex}</dd>
      </dl>)}
    </div>
  </>;
}
export interface WindowRow { side: Side; fromTime: string; toTime: string; replay?: Replay; error?: string }
export function Comparison({ title, rows, book }: { title: string; rows: WindowRow[]; book: Book }) {
  return <div className="lp-scroll"><table id="lp-comparison"><caption>Event window comparison: {title}</caption>
    <thead><tr>{['Window', 'Start (UTC)', 'End (UTC)', 'Coverage', 'Total', 'Inside', 'Outside', 'Unclassified', 'Gross stock traded', 'Gross settlement traded'].map(label => <th key={label} scope="col">{label}</th>)}</tr></thead>
    <tbody>{rows.map(row => {
      const a = row.replay?.analysis;
      return <tr key={row.side}><th scope="row">{row.side === 'before' ? 'Before acceptance' : 'After (including acceptance)'}</th><td>{row.fromTime}</td><td>{row.toTime}</td>
        {a?.coverage === 'COMPLETE' ? <><td>{coverageLabels.COMPLETE}</td><td>{String(total(a))}</td><td>{a.insideCount}</td><td>{a.outsideCount}</td><td>{a.unclassifiedCount}</td>
          {(['stock', 'settlement'] as const).map(role => <td key={role}>{amount(a.swaps.reduce((sum, swap) => sum + magnitude(swap[`${role}AmountRaw`]), 0n), book[role])}</td>)}
        </> : <td colSpan={7}>{a ? `${coverageLabels[a.coverage]} Window totals unavailable.` : row.error || 'Loading...'}</td>}
      </tr>;
    })}</tbody></table></div>;
}
