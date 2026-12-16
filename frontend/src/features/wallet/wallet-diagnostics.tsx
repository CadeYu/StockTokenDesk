'use client';

import {useEffect, useRef, useState} from 'react';
import type {QuotePreview} from '../trade/quotes';
import {allowances, receipt} from './diagnostics.mjs';
import {injectedWallet, onIdentityChange, rejected} from './provider';

export function WalletDiagnostics({selection}: {selection: QuotePreview}) {
  const [account, setAccount] = useState('');
  const [status, setStatus] = useState('');
  const [busy, setBusy] = useState(true);
  const [wrongChain, setWrongChain] = useState(false);
  const [allowance, setAllowance] = useState('Allowance unknown.');
  const [result, setResult] = useState('');
  const [hash, setHash] = useState('');
  const [available, setAvailable] = useState(false);
  const version = useRef(0), lookupVersion = useRef(0);
  const sync = useRef<(action?: 'connect' | 'switch') => Promise<void>>(null);
  useEffect(() => {
    const provider = injectedWallet();
    setAvailable(!!provider && selection.chainId === 4663);
    if (!provider || selection.chainId !== 4663) {
      setStatus(provider ? 'Unsupported review chain.' : 'No injected wallet found.');
      return;
    }
    async function refresh(action?: 'connect' | 'switch') {
      if (!provider) return;
      const run = ++version.current;
      const rpc = (method: string, params: unknown[] = []) => timedRequest(provider.request({method, params}));
      setBusy(true); setAccount(''); setWrongChain(false); setResult(''); setAllowance('Allowance unknown.'); setStatus('Checking wallet...');
      try {
        if (action === 'connect') await rpc('eth_requestAccounts');
        if (action === 'switch') await rpc('wallet_switchEthereumChain', [{chainId: '0x1237'}]);
        const [accounts, chain] = await Promise.all([rpc('eth_accounts'), rpc('eth_chainId')]);
        if (run !== version.current) return;
        if (!Array.isArray(accounts) || !/^0x[0-9a-f]{40}$/i.test(accounts[0])) { setStatus('Connect a wallet to inspect this review.'); return; }
        if (chain !== '0x1237') { setWrongChain(true); setStatus('Wrong chain. Select chain 4663.'); return; }
        const owner = accounts[0];
        setAccount(owner); setStatus(`Account ${owner} | Chain 4663`); setAllowance('Reading allowance...');
        try {
          const message = await allowances(rpc, selection, owner);
          if (run === version.current) setAllowance(message);
        } catch { if (run === version.current) setAllowance('Allowance unavailable. Retry the read.'); }
      } catch (error) {
        if (run === version.current) setStatus(rejected(error) ? 'Wallet request rejected. Reconnect when ready.' : 'Wallet unavailable. Reconnect to retry.');
      } finally { if (run === version.current) setBusy(false); }
    }
    sync.current = refresh;
    void refresh();
    const unsubscribe = onIdentityChange(provider, () => void refresh());
    provider.on?.('connect', refresh);
    return () => { version.current++; sync.current = null; unsubscribe(); provider.removeListener?.('connect', refresh); };
  }, [selection]);
  async function lookup() {
    const run = version.current, lookup = ++lookupVersion.current;
    const provider = injectedWallet();
    if (!provider || !account) return;
    if (!/^0x[0-9a-f]{64}$/i.test(hash.trim())) { setResult('Enter a 32-byte transaction hash.'); return; }
    setResult('Looking up receipt...');
    try {
      const message = await receipt((method: string, params: unknown[]) => timedRequest(provider.request({method, params})), hash.trim(), account);
      if (run === version.current && lookup === lookupVersion.current) setResult(message);
    } catch { if (run === version.current && lookup === lookupVersion.current) setResult('Receipt lookup unavailable. Retry the lookup.'); }
  }
  return <section data-wallet-panel=""><h4>Wallet diagnostics</h4><p>Signing disabled for this review.</p>
    <button type="button" data-wallet-connect="" disabled={!available || busy || !!account} onClick={() => void sync.current?.('connect')}>Connect wallet</button>
    {wrongChain && <button type="button" data-wallet-switch="" onClick={() => void sync.current?.('switch')}>Switch to chain 4663</button>}
    <p role="status" data-wallet-status="">{status}</p>
    <h5>Input token allowance</h5><p role="status" data-wallet-allowance="">{allowance}</p>
    <button type="button" data-wallet-refresh="" disabled={!account || busy} onClick={() => void sync.current?.()}>Refresh allowance</button>
    <h5>Look up a wallet transaction</h5><label>Transaction hash<input data-wallet-hash="" spellCheck={false} autoComplete="off" placeholder="0x..." value={hash} onChange={e => { lookupVersion.current++; setHash(e.target.value); setResult(''); }} /></label>
    <button type="button" data-wallet-lookup="" disabled={!account} onClick={lookup}>Check receipt</button>
    <p role="status" data-wallet-receipt="">{result}</p><p data-wallet-index="">Index status unknown.</p>
  </section>;
}

async function timedRequest(result: Promise<unknown>) {
  let timer: ReturnType<typeof setTimeout> | undefined;
  try { return await Promise.race([result, new Promise<never>((_, reject) => { timer = setTimeout(() => reject(Error('Wallet timed out.')), 30_000); })]); }
  finally { clearTimeout(timer); }
}
