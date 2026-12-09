import {createSubmissionJournal} from './wallet-submission.js';

export async function receiptText(record) {
  const gas = record.gasCostWei === null ? 'unknown' : `${record.gasCostWei} wei`;
  const received = record.receivedRaw === null ? 'unknown' : `${record.receivedRaw} raw (${record.intent.outputToken})`;
  let index = 'unknown';
  if (record.status === 'success' && record.intent.kind === 'swap' && record.intent.transaction.chainId === '0x1237' &&
      /^0x[0-9a-f]{40}$/i.test(record.intent.pool) && record.height != null) {
    const params = new URLSearchParams({height: record.height, blockHash: record.blockHash, transactionHash: record.hash});
    try {
      const response = await fetch(`/api/chains/4663/v3/pools/${record.intent.pool}/swap-index?${params}`, {cache: 'no-store', signal: AbortSignal.timeout(5000)});
      if (response.ok) {
        const {status} = await response.json();
        if (status === 'INDEXED') index = 'indexed';
        if (status === 'AWAITING_INDEX') index = 'awaiting index';
      }
    } catch { /* Receipt evidence remains available independently of the index. */ }
  }
  return `Receipt ${record.status}: ${record.hash}. Gas: ${gas}. Received: ${received}. Index status ${index}.`;
}

const panel = globalThis.document?.getElementById('wallet-history');
if (panel) {
  const button = panel.querySelector('button'), status = panel.querySelector('p');
  const label = panel.querySelector('label'), input = label.querySelector('input');
  let version = 0;
  const clear = () => { version++; status.textContent = ''; input.value = ''; label.hidden = true; button.disabled = false; };
  for (const name of ['accountsChanged', 'chainChanged', 'disconnect']) window.ethereum?.on?.(name, clear);
  button.onclick = async () => {
    const run = ++version; button.disabled = true;
    try {
      const provider = window.ethereum;
      if (!provider) throw Error('No wallet connected.');
      const [account] = await provider.request({method: 'eth_requestAccounts'});
      const chainId = await provider.request({method: 'eth_chainId'});
      const journal = createSubmissionJournal({chainId, account, provider});
      let record = journal.read();
      let message = 'No submission recorded for this wallet and chain in this tab.';
      if (record?.status === 'rejected') message = 'Wallet request rejected.';
      else if (record) {
        if (record.hash || input.value.trim()) record = await journal.recover(record.hash ?? input.value.trim());
        message = record.status === 'uncertain' ? 'Check wallet activity and enter the transaction hash.' :
          record.status === 'pending' ? `Pending confirmation: ${record.hash}` : await receiptText(record);
      }
      if (run === version) { label.hidden = record?.status !== 'uncertain'; status.textContent = message; }
    } catch (error) { if (run === version) status.textContent = error.message; }
    finally { if (run === version) button.disabled = false; }
  };
}
