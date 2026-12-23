"""Extend the frozen RHJ/USDG pool inventory through one finalized block."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone
import json
import os
from pathlib import Path
import tempfile
from time import sleep
from urllib.request import Request, urlopen

from rebuild_pool_discovery import decode_event

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / 'docs/project/snapshots/2026-12-07-rhj-uniswap-pool-discovery.json'
USDG = '0x5fc5360d0400a0fd4f2af552add042d716f1d168'


def rpc(endpoint, method, params):
    body = json.dumps(dict(jsonrpc='2.0', id=1, method=method, params=params)).encode()
    for attempt in range(3):
        try:
            request = Request(endpoint, data=body, headers={'Content-Type': 'application/json'})
            with urlopen(request, timeout=45) as response:
                data = json.load(response)
            if data.get('id') != 1 or data.get('result') is None:
                raise ValueError('RPC returned incomplete evidence')
            return data['result']
        except (OSError, ValueError):
            if attempt == 2:
                raise
            sleep(2 ** attempt)


def capture(endpoint):
    source = json.loads(SOURCE.read_text())
    chain = int(rpc(endpoint, 'eth_chainId', []), 16)
    if chain != source['chainId']:
        raise ValueError('Wrong chain')
    base = source['cutoff']['cutoffBlock']
    block = lambda tag: rpc(endpoint, 'eth_getBlockByNumber', [tag, False])
    if block(hex(base))['hash'] != source['cutoff']['cutoffBlockHash']:
        raise ValueError('Discovery anchor is no longer canonical')
    head = block('finalized'); end = int(head['number'], 16)
    if end < base:
        raise ValueError('RPC behind frozen inventory')
    addresses = {r['contractAddress'].lower() for r in source['records']}
    word = '0x' + USDG[2:].zfill(64)
    jobs = [(proto, side, start, min(start + 999999, end)) for proto in source['protocols']
            for side in range(2) for start in range(base + 1, end + 1, 1000000)]

    def scan(job):
        proto, side, start, stop = job
        cfg = dict(source['protocols'][proto], fromBlock=start, toBlock=stop)
        topics = [cfg['eventTopic']] + ([None] if proto == 'v4' else []) + ([None] if side else []) + [word]
        logs = rpc(endpoint, 'eth_getLogs', [dict(address=cfg['address'], fromBlock=hex(start),
                                                 toBlock=hex(stop), topics=topics)])
        if not isinstance(logs, list):
            raise ValueError('Invalid logs response')
        events = []
        for log in logs:
            pool = decode_event(proto, log, cfg)
            pair = {pool['currency0'], pool['currency1']}
            if USDG not in pair:
                raise ValueError('RPC returned an unrelated pair')
            if pair & addresses:
                events.append(dict(protocol=proto, log=log))
        return events

    with ThreadPoolExecutor(max_workers=3) as workers:
        events = [event for group in workers.map(scan, jobs) for event in group]
    if block(hex(end))['hash'] != head['hash']:
        raise ValueError('Finalized anchor changed; discard capture')
    return dict(chainId=chain, baseBlock=base, endBlock=end, endBlockHash=head['hash'],
                endTime=datetime.fromtimestamp(int(head['timestamp'], 16), timezone.utc).isoformat(), events=events)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    data = capture(os.environ['ROBINHOOD_RPC_URL'])
    with tempfile.NamedTemporaryFile('w', dir=args.output.parent, delete=False) as output:
        json.dump(data, output, separators=(',', ':'))
    os.replace(output.name, args.output)
    print(f"Captured {len(data['events'])} creations through finalized block {data['endBlock']}")
