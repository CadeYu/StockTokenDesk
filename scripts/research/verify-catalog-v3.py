"""Verify RHJ identities and USDG factory mappings at one canonical block for read-only previews."""
import argparse
import json
import os
import subprocess
import tempfile
import time
from pathlib import Path

CHAIN = 4663
USDG = '0x5fc5360d0400a0fd4f2af552add042d716f1d168'
FACTORY = '0x1f7d7550b1b028f7571e69a784071f0205fd2efa'
FEE = 10000
ZERO = '0x' + '0' * 64


def rpc(endpoint, calls):
    batch = [dict(jsonrpc='2.0', id=i, method=m, params=p) for i, (m, p) in enumerate(calls)]
    reply = subprocess.run(['curl', '-fsS', '--retry', '2', '--max-time', '30', '-H',
                            'Content-Type: application/json', '--data-binary', '@-', endpoint],
                           input=json.dumps(batch), capture_output=True, text=True, check=True)
    rows = sorted(json.loads(reply.stdout), key=lambda row: row['id'])
    if len(rows) != len(calls) or any(row['id'] != i or row.get('result') is None for i, row in enumerate(rows)):
        raise ValueError('Incomplete RPC batch; retain previous catalog')
    return [row['result'] for row in rows]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    endpoint = os.environ['ROBINHOOD_RPC_URL']
    chain, head = rpc(endpoint, [('eth_chainId', []), ('eth_getBlockByNumber', ['latest', False])])
    if int(chain, 16) != CHAIN:
        raise ValueError('Wrong chain')
    anchor = dict(blockHash=head['hash'], requireCanonical=True)

    def call(to, data):
        return 'eth_call', [dict(to=to, data=data), anchor]

    [precision] = rpc(endpoint, [call(USDG, '0x313ce567')]); settlement = dict(address=USDG, symbol='USDG', decimals=int(precision, 16))
    tokens = [(a, d['contractAddress'].lower()) for a in json.loads(args.directory.read_text())['assets']
              if a['status'] == 'ASSET_STATUS_ACTIVE' for d in a['deployments'] if d['chainId'] == CHAIN]
    if not tokens or len({addr for _, addr in tokens}) != len(tokens):
        raise ValueError('Empty or duplicate token identities')
    routes = []
    for start in range(0, len(tokens), 3):
        group = tokens[start:start + 3]
        requests = []
        for asset, addr in group:
            words = ''.join(a[2:].zfill(64) for a in sorted([addr, USDG]))
            requests.extend([call(addr, '0xf514ce36'), call(addr, '0x313ce567'),
                             call(FACTORY, '0x1698ee82' + words + format(FEE, '064x'))])
        results = iter(rpc(endpoint, requests))
        for asset, addr in group:
            uid, decimals, pool = next(results), int(next(results), 16), next(results)
            if uid.lower() != asset['id'].lower() or decimals != asset['tokenDecimals']:
                raise ValueError(f'RHJ identity or decimals mismatch at {addr}')
            if pool != ZERO:
                if len(pool) != 66 or pool[2:26] != '0' * 24:
                    raise ValueError('Invalid factory result')
                routes.append(dict(chainId=CHAIN, protocol='v3', feePips=FEE, poolId='0x'+pool[-40:],
                                   stock=dict(address=addr, symbol=asset['tokenSymbol'], decimals=decimals), settlement=settlement))
        time.sleep(.55)
    found = {r['stock']['address'] for r in routes}
    for asset, addr in tokens:
        if addr in found:
            continue
        fees = [3000, 500, 100]
        words = ''.join(a[2:].zfill(64) for a in sorted([addr, USDG]))
        pools = rpc(endpoint, [call(FACTORY, '0x1698ee82' + words + format(fee, '064x')) for fee in fees])
        for fee, pool in zip(fees, pools):
            if pool == ZERO:
                continue
            if len(pool) != 66 or pool[2:26] != '0' * 24:
                raise ValueError('Invalid factory result')
            routes.append(dict(chainId=CHAIN, protocol='v3', feePips=fee, poolId='0x'+pool[-40:],
                               stock=dict(address=addr, symbol=asset['tokenSymbol'], decimals=asset['tokenDecimals']), settlement=settlement))
            break
        time.sleep(.55)
    [end] = rpc(endpoint, [('eth_getBlockByNumber', [head['number'], False])])
    if end['hash'] != head['hash']:
        raise ValueError('Anchor changed')
    with tempfile.NamedTemporaryFile(mode='w', dir=args.output.parent, delete=False) as out:
        json.dump(sorted(routes, key=lambda r: r['stock']['address']), out, indent=2)
        out.write('\n')
    os.replace(out.name, args.output)
    print(f"Verified {len(tokens)} token identities and {len(routes)} pools at {int(head['number'], 16)} {head['hash']}")


if __name__ == '__main__':
    main()
