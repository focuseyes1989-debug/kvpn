# Managed Lightway VIP

Windows K VPN 1.8.5 and private Android Manager 1.7.0 add Lightway keys with the
existing managed installation identity, expiry, allowance and presence controls.

Manager: choose Lightway, create a key with days and optional total GB, then share
its protected activation QR/link with one Windows installation. Expiry starts at
creation. Windows: VIP > Lightway > Import key, then Use Lightway and Connect.
The Windows profile is encrypted with CurrentUser DPAPI. Its signing key remains
non-exportable in Windows CNG. A different installation cannot activate a bound key.
Reset device in Manager before moving it. Android K VPN Lightway is not implemented.

## Transport and enforcement

This managed mode uses Lightway TCP inside the existing mutually authenticated
TLS device gateway. It is different from the previous UDP password prototype;
its speed may differ. The unmodified native Lightway client connects to a fixed
local relay. The server dispatches the authenticated licence to the loopback-only
Lightway TCP backend (127.0.0.1:16443). Raw native passwords or copied inner settings
cannot reach a public backend. The old public UDP500 prototype is stopped.

The shared licence store reserves uploaded and downloaded inner-stream bytes
atomically before forwarding. The total includes Lightway protocol overhead and
excludes outer mTLS overhead, consistent with existing VIP accounting. Quota stops
forwarding at the shared limit. Expiry, disable, reset and deletion close active
streams via the server watchdog (approximately one second). Manager presence uses
active device gateway streams and updates on its normal refresh interval.

Keys are stored in a separate encrypted slot from existing managed VIP. WARP,
Outline, Trojan, existing device identities and family licences are retained. The
SQLite migration adds a protocol field with existing rows defaulting to vless.

Native Online and HTTPS exit matching the private VPS are both required before
Connected. For the local managed relay, native routing is noexec; K VPN installs
only its own split default routes on KVPN-Lightway, then removes them on disconnect.
Native DNS handling uses upstream's lightway-dns NRPT rule. Disconnect requests a
graceful Ctrl+C shutdown; forced fallback clears that named rule. Do not run another
native Lightway app concurrently because upstream uses the same NRPT comment.
No always-on kill switch. IPv4 only; detected physical IPv6 gateways are rejected.

## Build and deployment

Run windows/prepare-lightway.ps1 before a fresh standalone dotnet build; the Windows
build script runs it automatically. Official binaries and Wintun are embedded and
hash checked before execution. The unmodified Lightway source commit is
fe3bacc75e293339943024e347e9f8474282f61b. See THIRD-PARTY.txt and LIGHTWAY-LICENSE.txt.
The original eight-file update package format is retained for older updaters.

The private Manager repository contains server/setup_lightway.py, the service/store
migration and their tests. The backend runs without a public native listener.
A daily certificate timer renews its server certificate under a stable private CA.
Runtime passwords, CA private keys, activation links and databases are not in Git.

## Validation

- Isolated tests cover binding, protocol dispatch, exact shared quota, disable,
  expiry and existing VIP/Outline/Trojan behavior.
- Live Windows test: non-exportable identity; second CSR denied; actual native
  Lightway HTTPS verified; a dedicated 250000-byte allowance cut the tunnel at
  exactly 250000 combined bytes. Only that temporary test key was then deleted.
- A key created from the phone's Manager UI was activated on Windows, downloaded
  a complete HTTPS payload and updated usage. Manager showed Online now.
- Native routes and the upstream NRPT rule were absent after disconnect.

The legacy UDP test routines remain internal regression helpers. Normal VIP UI
accepts Manager activation keys, not password JSON profiles. This local change does
not publish either application; public release requires the usual source/license
and release checks.
