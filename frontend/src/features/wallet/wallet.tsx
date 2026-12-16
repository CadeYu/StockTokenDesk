'use client';

import {useEffect, useLayoutEffect, useRef, useState} from 'react';
import type {QuotePreview} from '../trade/quotes';
import {WalletDiagnostics} from './wallet-diagnostics';
import {executionSession, initialExecution} from './execution.mjs';
import {receiptText} from './recovery.mjs';
import {createSubmissionJournal} from './submission.mjs';
import {injectedWallet, onIdentityChange, rejected} from './provider';
import './wallet.css';

interface ReviewProps {
  selection: QuotePreview;
  validate: (fresh: unknown) => boolean;
  localFork?: boolean;
  mainnetExecution?: boolean;
}

export function WalletReview(props: ReviewProps) {
  return props.localFork === true || props.mainnetExecution === true
    ? <ExecutionReview {...props} /> : <WalletDiagnostics selection={props.selection} />;
}

function ExecutionReview({selection, validate, localFork = false}: ReviewProps) {
  const [view, render] = useState(initialExecution);
  const perform = useRef<ReturnType<typeof executionSession> | null>(null);
  const input = useRef<HTMLInputElement>(null);
  useLayoutEffect(() => {
    const controller = new AbortController();
    perform.current = executionSession({selection, validate, localFork, signal: controller.signal, provider: injectedWallet(), render});
    return () => { controller.abort(); perform.current = null; };
  }, [selection, validate, localFork]);
  return <section data-wallet-panel="">
    <h4>{localFork ? 'Local fork execution / 31337' : 'Mainnet execution / 4663'}</h4>
    {view.terms && <pre data-terms="">{view.terms}</pre>}
    <p role="status">{view.status}</p>
    {view.manualHash && <label>Wallet transaction hash <input ref={input} spellCheck={false} autoComplete="off" /></label>}
    <button type="button" disabled={view.busy} onClick={() => void perform.current?.(input.current?.value)}>{view.label}</button>
    {view.canRecheck && <button type="button" disabled={view.busy} onClick={() => void perform.current?.('', true)}>Recheck last receipt</button>}
  </section>;
}

export function WalletHistory() {
  const [status, setStatus] = useState('');
  const [busy, setBusy] = useState(false);
  const [manual, setManual] = useState(false);
  const input = useRef<HTMLInputElement>(null);
  const version = useRef(0);
  useEffect(() => {
    const unsubscribe = onIdentityChange(injectedWallet(), () => {
      version.current++; setBusy(false); setManual(false); setStatus('');
    });
    return () => { version.current++; unsubscribe(); };
  }, []);
  async function lookup() {
    const run = ++version.current;
    const hash = input.current?.value.trim();
    setBusy(true);
    try {
      const provider = injectedWallet();
      if (!provider) throw Error('No wallet connected.');
      const accounts = await provider.request({method: 'eth_requestAccounts'});
      if (!Array.isArray(accounts) || typeof accounts[0] !== 'string') throw Error('No wallet account selected.');
      const chainId = await provider.request({method: 'eth_chainId'});
      const journal = createSubmissionJournal({chainId, account: accounts[0], provider});
      let record = journal.read();
      if (record && record.status !== 'rejected' && (record.hash || hash)) record = await journal.recover(record.hash ?? hash);
      let message;
      switch (record?.status) {
        case undefined: message = 'No submission recorded for this wallet and chain in this tab.'; break;
        case 'rejected': message = 'Wallet request rejected.'; break;
        case 'uncertain': message = 'Check wallet activity and enter the transaction hash.'; break;
        case 'pending': message = `Pending confirmation: ${record.hash}`; break;
        default: message = await receiptText(record);
      }
      if (run === version.current) { setManual(record?.status === 'uncertain'); setStatus(message); }
    } catch (error) {
      if (run === version.current) setStatus(`${rejected(error) ? 'Wallet request rejected.' : error instanceof Error ? error.message : 'Lookup failed.'} Check wallet activity and retry the lookup.`);
    } finally { if (run === version.current) setBusy(false); }
  }
  return <details id="wallet-history" data-wallet-panel=""><summary>Recover last wallet transaction</summary>
    <button type="button" disabled={busy} onClick={lookup}>Check last submission</button>
    {manual && <label>Wallet transaction hash <input ref={input} spellCheck={false} autoComplete="off" /></label>}
    <p role="status">{status}</p>
  </details>;
}
