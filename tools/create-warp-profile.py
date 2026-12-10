"""Create a consumer WARP profile. Personal profiles must not be embedded in APKs.
The --public-bootstrap flag instead creates a dedicated, intentionally public, setup-only profile.
Requires: pip install cryptography
Example: python tools/create-warp-profile.py --proxy http://127.0.0.1:2080
"""
import argparse
import base64
import datetime
import json
from pathlib import Path
import urllib.request
from cryptography.hazmat.primitives.asymmetric.x25519 import X25519PrivateKey
from cryptography.hazmat.primitives.serialization import Encoding, PublicFormat, PrivateFormat, NoEncryption

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--proxy', help='Optional existing local HTTP proxy for registration')
parser.add_argument('--output', default='private/K-VPN-Android.conf')
parser.add_argument('--public-bootstrap',action='store_true')
args = parser.parse_args()
path = Path(args.output)
if path.exists():
    raise SystemExit('Output already exists; keep the existing profile or choose another filename.')
key = X25519PrivateKey.generate()
b64 = lambda data: base64.b64encode(data).decode('ascii')
body = dict(key=b64(key.public_key().public_bytes(Encoding.Raw, PublicFormat.Raw)), install_id='', fcm_token='', serial_number='', locale='en_US', model='K VPN public setup' if args.public_bootstrap else 'K VPN Android', type='Android', key_type='curve25519', tunnel_type='wireguard', os_version='16.0.0', tos=datetime.datetime.now(datetime.timezone.utc).isoformat())
request = urllib.request.Request('https://api.cloudflareclient.com/v0a5641/reg', json.dumps(body).encode(), headers={'Content-Type':'application/json; charset=UTF-8', 'User-Agent':'1.1.1.1/6.38.9-5641 (Android 16.0.0)', 'CF-Client-Version':'a-6.38.9-5641'})
handlers = [urllib.request.ProxyHandler({'https':args.proxy})] if args.proxy else []
opener = urllib.request.build_opener(*handlers)
with opener.open(request, timeout=25) as response:
    result = json.load(response)
root = result.get('result', result)
config = root['config']
reserved = ','.join(str(value) for value in base64.b64decode(config['client_id']))
addresses = config['interface']['addresses']
peer = config['peers'][0]
text = '[Interface]\nPrivateKey = ' + b64(key.private_bytes(Encoding.Raw, PrivateFormat.Raw, NoEncryption())) + '\nAddress = ' + addresses['v4'] + '/32, ' + addresses['v6'] + '/128\nDNS = 1.1.1.1, 1.0.0.1\nMTU = 1280\n\n[Peer]\nPublicKey = ' + peer['public_key'] + '\nAllowedIPs = 0.0.0.0/0, ::/0\nEndpoint = 188.114.98.205:4500\nPersistentKeepalive = 25\n'
path.parent.mkdir(parents=True, exist_ok=True)
text = text.replace('MTU = 1280\n', 'MTU = 1280\nReserved = ' + reserved + '\n').replace('188.114.98.205:4500','188.114.98.1:500')
if args.public_bootstrap:
    text = '# PUBLIC SETUP-ONLY PROFILE. NOT A PERSONAL OR ADMINISTRATIVE CREDENTIAL.\n' + text
path.write_text(text, encoding='utf-8')
print('Created public setup-only profile at' if args.public_bootstrap else 'Created private device profile at', path)
