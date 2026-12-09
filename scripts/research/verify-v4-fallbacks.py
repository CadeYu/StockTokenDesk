"""Select a static USDG pool for RHJ assets without a catalog v3 preview."""
import argparse
import gzip
import importlib.util
import json
import os
from pathlib import Path

spec = importlib.util.spec_from_file_location('catalog', Path(__file__).with_name('verify-catalog-v3.py'))
catalog = importlib.util.module_from_spec(spec)
spec.loader.exec_module(catalog)
MANAGER = '0x8366a39cc670b4001a1121b8f6a443a643e40951'
INITIALIZE = '0xdd466e674ea557f56295e2d0218a125ea4b4f0f6f3307b95f85e6110838d6438'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ['directory', 'v3', 'logs', 'output']:
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    v3 = json.loads(args.v3.read_text())
    covered = {r['stock']['address'] for r in v3}
    assets = {d['contractAddress'].lower(): a for a in json.loads(args.directory.read_text())['assets']
              for d in a['deployments'] if d['chainId'] == catalog.CHAIN and a['status'] == 'ASSET_STATUS_ACTIVE'}
    missing = assets.keys() - covered
    endpoint = os.environ['ROBINHOOD_RPC_URL']
    [chain] = catalog.rpc(endpoint, [('eth_chainId', [])])
    if int(chain, 16) != catalog.CHAIN:
        raise ValueError('Wrong chain')
    routes = {}
    with gzip.open(args.logs, 'rt') as logs:
        for line in logs:
            if not any(a[2:] in line for a in missing):
                continue
            log = json.loads(line)['log']
            topics = log['topics']
            if log['address'].lower() != MANAGER or topics[0] != INITIALIZE or log['removed']:
                continue
            pair = {'0x' + word[-40:] for word in topics[2:4]}
            if catalog.USDG not in pair or not pair.intersection(missing):
                continue
            addr = next(iter(pair.intersection(missing)))
            data = log['data'][2:]
            fee, spacing, hooks = [int(data[i:i+64], 16) for i in (0, 64, 128)]
            if hooks or not 0 < fee <= 10000 or not 0 < spacing <= 32767:
                continue
            if addr in routes and routes[addr][0]['feePips'] <= fee:
                continue
            route = dict(chainId=catalog.CHAIN, protocol='v4', poolId=topics[1], feePips=fee, tickSpacing=spacing,
                         hooks='0x'+'0'*40, stock=dict(address=addr, symbol=assets[addr]['tokenSymbol'],
                         decimals=assets[addr]['tokenDecimals']), settlement=v3[0]['settlement'])
            routes[addr] = route, log
    for route, log in routes.values():
        [receipt] = catalog.rpc(endpoint, [('eth_getTransactionReceipt', [log['transactionHash']])])
        if receipt['blockHash'] != log['blockHash'] or not any(all(actual[k] == log[k] for k in
                ('address','topics','data','logIndex','blockHash')) for actual in receipt['logs']):
            raise ValueError('Unconfirmed Initialize evidence')
    args.output.write_text(json.dumps([routes[a][0] for a in sorted(routes)], indent=2)+'\n')


if __name__ == '__main__':
    main()
