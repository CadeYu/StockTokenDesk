"""Exercise MVC, its access log and the WebClient against a local RPC fixture."""
import json
import os
import re
import subprocess
import tempfile
import threading
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen

POOL = '0x2ef5945cd5664876b6481fdacfaa2942995a4da8'
V4_POOL = '0x8e0915e4860ad0426dd2f740f44cf6f4f675ae8c9f6a0ad42e323aba809a6149'
PRIVATE = 'credential-marker-never-log'


class Rpc(BaseHTTPRequestHandler):
    def do_POST(self):
        payload = json.loads(self.rfile.read(int(self.headers['Content-Length'])))
        method, sequence = payload['method'], payload['id']
        if method == 'eth_chainId':
            result = hex(4663)
        elif method == 'eth_getBlockByNumber':
            result = {'number': '0x1', 'hash': '0x' + '1' * 64}
        elif payload['params'][0]['data'] == '0xdc4c90d3':
            result = '0x' + '8366a39cc670b4001a1121b8f6a443a643e40951'.zfill(64)
        elif payload['params'][0]['data'].startswith('0x1698ee82'):
            result = '0x' + POOL[2:].zfill(64)
        else:
            result = '0x'
            if self.server.mode == 'timeout':
                time.sleep(11)
            else:
                sequence += 1
        reply = {'jsonrpc': '2.0', 'id': sequence, 'result': result}
        if self.server.mode == 'liquidity' and result == '0x':
            reply = {'jsonrpc': '2.0', 'id': payload['id'], 'error': {'code': 3, 'message': 'execution reverted',
                     'data': '0x7a5ed734' + V4_POOL[2:]}}
        response = json.dumps(reply).encode()
        self.send_response(200)
        self.send_header('Content-Length', str(len(response)))
        self.end_headers()
        try:
            self.wfile.write(response)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def log_message(self, *args):
        pass


def verify(base, logfile, rpc):
    ids = set()

    def check(path, status, *, body=None, method='GET', contains=()):
        headers = {'Authorization': 'Bearer ' + PRIVATE, 'X-Request-Id': PRIVATE}
        if body is not None:
            headers['Content-Type'] = 'application/json'
        request = Request(base + path, headers=headers, data=body, method=method)
        try:
            reply = urlopen(request, timeout=20)
        except HTTPError as error:
            reply = error
        with reply:
            assert reply.status == status, (status, reply.status, path)
            result = reply.read()
            request_id = reply.headers['X-Request-Id']
            assert uuid.UUID(request_id) and request_id not in ids
            ids.add(request_id)
            if status >= 400:
                assert reply.headers.get_content_type() == 'application/problem+json'
                problem = json.loads(result)
                assert problem['requestId'] == request_id and problem['code']
                assert PRIVATE.encode() not in result
                if problem['code'] == 'INSUFFICIENT_LIQUIDITY':
                    assert problem['reason'] == problem['code']
                if status == 405:
                    assert 'GET' in reply.headers['Allow']
        for _ in range(50):
            lines = [line for line in logfile.read_text().splitlines() if 'requestId=' + request_id in line]
            if lines:
                break
            time.sleep(.02)
        assert len(lines) == 1, lines
        for token in contains:
            assert token in lines[0], (token, lines[0])
        return problem['code'] if status >= 400 else None

    route = '/api/chains/4663/v3/pools/' + POOL + '/quote'
    query = '?direction=BUY&amountInRaw=1000000&slippageBps=50&token=' + PRIVATE
    check('/api/catalog?q=RBLX', 200, contains=('path=/api/catalog', 'q=RBLX'))
    check('/api/catalog?q=' + PRIVATE, 200, contains=('q=[redacted]',))
    check('/api/catalog', 405, method='POST')
    check('/api/' + PRIVATE, 404, contains=('path=/api/[unmatched]',))
    check(route + '?direction=' + PRIVATE, 400)
    for rpc.mode, diagnostic in [('mismatch', 'v3.quoter.response_id_mismatch'), ('timeout', 'v3.quoter.timeout')]:
        code = check(route + query, 503, contains=('path=' + route, diagnostic, 'amountInRaw=1000000', 'direction=BUY'))
        assert code == 'QUOTE_SOURCE_UNAVAILABLE', code
    rpc.mode = 'liquidity'
    assert check('/api/chains/4663/v4/pools/' + V4_POOL + '/quote' + query, 422) == 'INSUFFICIENT_LIQUIDITY'
    check('/api/mainnet/execution-plans', 400, method='POST', body=b'{"account":"' + PRIVATE.encode() + b'"')
    check('/api/mainnet/execution-plans', 503, method='POST', body=json.dumps({
        'protocol': 'v3', 'pool': POOL, 'direction': 'BUY', 'amountInRaw': '1234', 'slippageBps': 10,
        'account': PRIVATE}).encode(), contains=('amountInRaw=1234', 'protocol=v3'))
    assert PRIVATE not in logfile.read_text()
    print(f'{len(ids)} HTTP requests correlated with distinct access logs; redaction and RPC failures verified')


def main():
    rpc = ThreadingHTTPServer(('127.0.0.1', 0), Rpc)
    threading.Thread(target=rpc.serve_forever, daemon=True).start()
    env = {**os.environ, 'ROBINHOOD_RPC_URL': f'http://127.0.0.1:{rpc.server_port}/{PRIVATE}',
           'MAINNET_ELIGIBILITY_URL': '', 'SPRING_PROFILES_ACTIVE': 'mainnet-execution'}
    cmd = ['java', '-cp', env['CLASSPATH'], 'dev.stocktokendesk.catalog.CatalogApplication', '--server.port=0']
    try:
        with tempfile.TemporaryDirectory() as folder:
            log = Path(folder, 'server.log')
            with log.open('w') as output, subprocess.Popen(cmd, env=env, stdout=output, stderr=subprocess.STDOUT) as app:
                try:
                    for _ in range(300):
                        port = re.search(r'Tomcat started on port (\d+)', log.read_text())
                        if port:
                            break
                        if app.poll() is not None:
                            raise RuntimeError('Application startup failed')
                        time.sleep(.1)
                    assert port, 'Application did not start'
                    verify('http://127.0.0.1:' + port[1], log, rpc)
                finally:
                    app.terminate()
    finally:
        rpc.shutdown()
        rpc.server_close()


if __name__ == '__main__':
    main()
