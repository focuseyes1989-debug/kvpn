# K VPN

Windows desktop app: **Windows 1.6.1**, Windows 10/11 x64. See [Windows build and usage](windows/README.md). The Android and Windows release channels are separate.

Native Android app with K branding, one connect button, built-in Free WARP, optional configuration import and real tunnel byte counters. Current release: **1.10.3**. Android 8.0/API 26 or newer.

Download the signed APK from [GitHub Releases](https://github.com/focuseyes1989-debug/kvpn/releases/latest).

Download page: **https://focuseyes1989-debug.github.io/kvpn/**. Its static source is in `docs/`; the download button checks GitHub for the latest APK and retains a static APK link if the API is unavailable.

## Android Soft Light Glass (1.10.3)

The connection switch, traffic cards, network picker, VIP page and dialogs use frosted surfaces and touch highlights over the launcher's multicolor palette and network globe. Wallpaper blur is cached; it never captures other windows or app content. Header controls remain icon-only, and the connection switch keeps its existing touch boundary and red/blue/green states. The idle connection hint and VIP allowance caption are removed from the main page; update notifications sit in the bottom footer in both orientations. Existing profiles, VIP access and settings are preserved when installing over the current app.

## Faster Android WARP discovery (1.9.4)

Automatic WARP route selection prioritizes port 500, uses short elapsed-time verification budgets and retains a patient retry for slower networks. Successful routes are saved for later connections. Manual endpoints stay exact; connection verification still requires a valid WARP HTTPS trace. The switch is slightly smaller, and the blue connecting thumb stays in the disconnected position. See [route behavior and phone measurements](ANDROID-WARP-ROUTES.md).

## Android launcher icon (1.9.3)

The launcher icon has a multicolor cyan/blue/purple/pink/orange gradient and a high-contrast white K. Adaptive foreground/background layers support launcher masks, with a matching fallback and an Android 13+ monochrome variant for system-themed icons. The launcher theme controls themed-icon colors.

## Android speed test and battery improvements (1.9.2)

Use the speedometer icon or Settings → Internet speed test. The minimal light/dark UI shows a large live download number and one start/stop/retry control. More details contains upload, HTTPS latency, route and transferred data. Tests are user-started and use about 8.5 MiB payload plus overhead. Connected VPN tests use the owned VPN route; DNS-only keeps its configured DNS with ordinary split routing. Results are short estimates to Cloudflare, not guaranteed ISP speeds. [Measurement and validation details](ANDROID-SPEED-TEST.md).

Background status checks are reduced and unchanged notifications are not rewritten. The visible UI renews an expiring telemetry subscription; hidden UI does not trigger periodic counter reads. WARP keepalive and the native foreground connection remain enabled. A 75-second screen-off WARP check passed; actual battery percentage savings and long-duration/deep-sleep behavior have not been established. [Battery implementation and limits](ANDROID-BATTERY.md).

## DNS-only mode (Android 1.9.0 / Windows 1.6.0)

Choose network → **1.1.1.1 · DNS only** encrypts system DNS queries over HTTPS while ordinary traffic keeps its original connection and IP. WARP remains a separate choice. DNS-only does not replace a VPN for IP/SNI-based blocks. Private DNS and applications with their own resolver can bypass system DNS.

Android includes a matching globe/card UI and WARP connection/switching fixes using the isolated native engine. Existing profiles, automatic endpoint selection and verified profile recovery remain available. See [DNS-only implementation and validation](DNS-ONLY.md).

## Android Tor mode (1.8.2, experimental)

Choose network → **Tor · Automatic circuit**, then Connect → Agree & connect.
No account, access key or VPS is required. TCP and DNS use Tor; other UDP is
blocked, so this mode does not support general UDP calls/games. It does not add
Tor Browser's fingerprint protections. Country/speed/availability are not guaranteed.
The first bootstrap can take minutes. A previously consented personal WARP profile
may carry Tor's relay connections on blocked networks; the UI explicitly shows
WARP transport and the final exit must still pass check.torproject.org's `IsTor`
check plus independent HTTPS. Successful transport choice is remembered.

Native byte totals are not carrier billing. With Tor-over-WARP, the current engine
tracker includes application TUN flows and internal Tor relay flows, so these
figures include transport traffic and may count payload at both layers.
Android 1.8.2 and Windows 1.5.0 include experimental Tor mode. Windows full-system Tor testing remains pending; its isolated Tor proxy/HTTPS check passed.
The upstream Java/native build pins are documented in
[third-party/tor-android/README.md](third-party/tor-android/README.md).

## Ready-made use

1. Install `dist/K-VPN-1.9.4.apk`.
2. Tap **Connect** and accept the first-use Cloudflare terms explanation.
3. Approve Android's VPN connection request. No `.conf` file is required.
4. The app finds a working setup route, creates a separate WARP identity for this device over that temporary tunnel, stores it encrypted, switches to the personal identity and verifies WARP again.
5. Later connections reuse the personal profile and last verified endpoint. No setup registration is repeated.

Connected is shown only after a certificate-validated HTTPS request through the selected tunnel confirms WARP. The temporary shared setup connection is never presented as a finished personal connection.

No VPS, payment card, developer account, ads or analytics are required. Cloudflare handles the VPN traffic under its own terms and policies. K VPN is independent and is not endorsed by Cloudflare or WireGuard.

## App updates

Open **Settings → Check for updates**, or tap the version at the bottom of the home screen. A quiet daily check can also show an update banner. The app checks stable releases in this GitHub repository, then downloads the APK only after you choose **Download & install**.

The download's size and SHA-256 digest are checked against GitHub release metadata. The APK must have the same package name and signing certificate as the installed K VPN, with a higher version code. Invalid, foreign or older APKs are not sent to the installer. A read-only content provider grants Android's installer temporary access to the verified update file only.

Android may ask you to allow updates from K VPN once. You must choose that permission and approve installation yourself; the app does not install silently. Normal signed updates preserve local profiles and settings. Installation can stop the active VPN connection, which you can reconnect afterward. GitHub Releases remains available as a browser fallback.

## Connected appearance and first-use setup

The in-app K badge, power icon and verified status turn green only after WARP is verified. The outer ring is a full circle when connected; while connecting, a complete gradient ring rotates instead of a partial arc.

The first connection takes longer because it finds a usable setup route, registers a private device identity, then switches to and verifies that personal connection. The UI labels these three steps. Later connections reuse the encrypted identity and saved endpoint, avoiding registration and the temporary setup tunnel. Network latency and endpoint filtering still affect timing. Settings includes **Why is first connection slower?** for this explanation.

## Optional import and default profile

Settings → **Connection profile** provides:

- **Use built-in Free WARP (default)**: returns to the device's own built-in profile. An imported profile is retained separately.
- **Import a WireGuard .conf file**: selects an existing WARP WireGuard configuration.
- **Paste a WARP configuration**: imports configuration text.

Import is optional. Imports and personal built-in profiles occupy separate encrypted slots, so importing does not overwrite the built-in identity. The device-specific built-in profile is created on first use. Existing imports from 1.0.x are retained after an APK update.

Imported WARP profiles require one peer, interface address, DNS, full IPv4/IPv6 default routes and no per-app split tunnel rules. The current client verifies WARP and is not intended as a general-purpose client for arbitrary VPN providers.

**Endpoint & route** accepts host:port and controls automatic fallback. Up to 32 WARP address/port combinations are attempted; a verified endpoint is saved and tried first next time. `188.114.98.1:500` worked on the target phone Wi-Fi during the 1.0.4 test.

## Credentials and sharing

The APK and source archive intentionally include **four dedicated public setup-only WireGuard profiles** under `app/src/main/assets/warp-bootstrap-*.conf`. They are shared bootstrap transport credentials, not personal profiles, administrative API tokens, release signing keys or the user's existing WARP configuration. Their keys are extractable by design and must never be treated as secret account-control credentials.

These setup tunnels are used only for first-use registration, especially on networks that cannot reach Cloudflare's registration API directly. The app switches to a freshly generated per-device identity and verifies that connection before showing Connected. Setup assets are chosen from a small randomized pool to reduce startup collisions; this is not a high-concurrency provisioning service. Upstream filtering, API limits, asset revocation or many simultaneous initial activations can still prevent setup.

Personal/imported profiles are AES-GCM encrypted with a non-exportable Android Keystore key in the no-backup directory. They are excluded from APKs and the shareable source ZIP. No user-specific profile is embedded. Uninstalling or clearing app data removes the local personal identity; a new one will be created next time.

The four public setup profiles were created separately for this distribution; existing private profiles were not reused. To replace public setup assets intentionally, use `tools/create-warp-profile.py --public-bootstrap --output ...`; do not substitute a personal profile. No Cloudflare registration/account-management tokens are bundled.

## Network limits

Consumer WARP registration uses an unofficial upstream API and can change. Built-in setup still requires a reachable WARP UDP route and a working registration response through it. If setup fails, retry or optionally import a compatible personal WARP configuration.

The official WireGuard Android tunnel library supplies encryption. WARP reserved bytes are translated by a local UDP relay whose upstream socket is protected from the VPN. Amnezia obfuscation and MASQUE are not implemented. No country selector, anonymity guarantee or always-on kill switch is promised.

## Build

Requirements: JDK 17, Android SDK platform/build tools 35, internet access to Google Maven, Maven Central and Gradle. Wrapper: Gradle 8.9 with distribution checksum; Android Gradle Plugin 8.7.3.

Windows:

    ./create-signing-key.ps1 -JavaHome 'C:/path/to/jdk-17'
    ./build-apk.ps1 -JavaHome 'C:/path/to/jdk-17'

Create a signing key only on a new checkout. The original key and generated credentials remain locally in `signing/kvpn-release.jks` and `signing.properties`. Keep both private and backed up for compatible updates. Neither is included in the source archive.

Set JAVA_HOME and ANDROID_HOME, or configure local.properties with sdk.dir. The scripts detect the usual local SDK path.

Development without a release key:

    ./gradlew.bat assembleDebug testDebugUnitTest lintDebug

Signed release after configuring signing:

    ./gradlew.bat assembleRelease lintRelease testDebugUnitTest

Package shareable source:

    python tools/package-source.py

The archive includes intentionally public setup assets, and excludes device profiles, signing material, local SDK paths and build caches.

## Implementation

- MainActivity: UI, optional import, source selection, first-use terms and Android VPN consent.
- ProfileRepository: separate built-in and imported slots; temporary bootstrap selection without promoting shared keys to personal storage.
- ProfileStore: Android Keystore/AES-GCM persistence.
- VpnController: endpoint fallback, first-use provisioning, native tunnel lifecycle and verified connection state.
- WarpRelay: protected UDP transport with WARP reserved-byte translation.
- TunnelService: foreground lifecycle and disconnect notification.
- WarpApi: device-specific consumer registration.
- AppUpdater / UpdatePolicy / UpdateFileProvider: validated release downloads and user-approved Android update installation.

See TESTING.md for the exact build/device checks and their limits.

## Upstream

- WireGuard library `com.wireguard.android:tunnel:1.0.20260102`: https://github.com/WireGuard/wireguard-android
- API compatibility reference: https://github.com/ViRb3/wgcf
- Terms: https://www.cloudflare.com/application/terms/
- Privacy: https://www.cloudflare.com/application/privacypolicy/

See THIRD_PARTY_NOTICES.md and LICENSES for dependency attribution.

### VPN IP country display

After connection, the app makes one HTTPS request over the VPN network to [ipwho.is](https://ipwhois.io/documentation) for the public exit IP and estimated country. The provider sees the VPN exit IP; the result is kept in memory and is hidden on disconnect. Flags are generated offline. Lookup failure does not interrupt the VPN. IP country estimates may differ from other websites and do not identify the physical WARP server.

Android 1.17.10 adds optional **Home → ISP** details above the Connect switch. Tap the header provider to refresh. Enabling it allows HTTPS requests to IPinfo while the app is visible. IPinfo sees the source address of each lookup. The original provider is sampled before connecting and can reflect a router-level VPN. A connected full tunnel uses its own Android network for the separate exit sample. If the original sample is unavailable, disconnect to obtain it. DNS-only has no separate exit. Timing measures HTTPS response headers, including connection setup, and city names are approximate. Only the enable preference persists. Tap **Settings → Turn off ISP details** to clear the in-memory samples.

### Automatic built-in profile recovery

On Connect, after eight failed route attempts (or after all routes when fewer are enabled), a saved built-in profile gets one recovery attempt. Unreadable built-in profiles also enter recovery. The app tries the four bundled setup identities on the saved endpoint and known fallback, registers at most one new personal identity only after setup WARP verification, verifies the new tunnel, and then atomically saves it. Failures/cancellation preserve the previous stored identity. Registration attempts have a persistent 30-minute cooldown. Imported profiles are never automatically replaced. Recovery requires an accessible setup route and registration API; it cannot overcome a network that blocks all WARP traffic. No continuous background profile regeneration is performed.

### Appearance

Light is the default regardless of the phone dark-mode preference. Tap the moon/sun icon in the header to change theme; the choice is saved locally. The app uses Android native dialogs, input controls and touch feedback, and adjusts status/navigation bar icon contrast to its theme. Theme changes recreate the screen without restarting the VPN service.


## Android Free VPN mode

Android 1.18.0 adds **Networks → OpenVPN → Auto / UDP / TCP**. Choose the transport, then tap a country. Auto transport tries UDP first and falls back to TCP. Auto country selection can try multiple countries. Choosing a specific country restricts retries to that country. UDP shows server counts and TCP shows measured TCP response times. Refresh the directory to retry a live lookup.

Free VPN runs certificate-only OpenVPN in a separate Android VpnService process. An accepted and configured personal WARP profile can carry the connection to the community server. The app prioritizes previously verified servers when they are still listed. WARP retains its separate encrypted personal and imported profiles.

Free VPN asks for community logging consent before its first connection. VPN Gate logs connections for 3+ months and volunteer servers retain packet-header logs for 2+ weeks. Country availability, speed and IP geolocation can change. It is not a no-logs service. The country picker tries the live directory with a deadline, then a dated cache; connecting uses the validated cached list without waiting on a blocked API. Public directory caches are shared atomically between the UI and VPN processes. IP-country lookup goes through the VPN. DNS is tunneled, community IPv6 egress is blocked, and HTTPS verification is explicitly bound to the app-owned Android VPN network. Reconnect if the underlying Wi-Fi/mobile network changes. Traffic counters are unavailable in this community mode.

Build the native AAR as documented in android-engine/README.md, copy it into app/libs/, then run build-apk.ps1. This combined Android build is GPL-3.0-or-later; source and notices are included. Physical-device tests verified Japan Free VPN, WARP, and Japan → WARP → Japan switching. Free VPN uses signature-protected internal control and status messages; no profile key is sent over IPC.


Android 1.7.5 and Windows 1.3.2 add Free VPN Auto selection, country TCP-response samples and immediate country selection with a single tap/click. Samples are not VPN throughput tests. Android also includes a compact two-column landscape screen and an icon-only header. WARP and existing profiles remain available.


## Android free Shadowsocks provider (1.8.0)

Android 1.8.1 previews also show native-mode download/upload totals for OpenVPN, Shadowsocks and VLESS. These are routed application bytes from the active engine, sampled about every 1.5 seconds, not carrier billing totals or transfer rates. A fresh engine starts from zero; WARP retains its backend counters.

Choose network → Free Shadowsocks · VPNBook loads the provider’s current public server keys (Poland/Canada) and keeps an encrypted, separate cache. No provider key is bundled in the APK or source. Choose a provider server or Auto, then Connect and review the provider consent. If direct access to VPNBook is blocked, connect WARP and use Settings → Free Shadowsocks keys (refresh), disconnect WARP, then choose Shadowsocks. The ＋ action accepts a current public VPNBook ss:// key copied on another working network. Only the three explicitly supported VPNBook hostnames and supported AEAD ciphers are accepted; this is not general ssconf:// subscription import. Cache freshness is 15 minutes with a 24-hour offline fallback; keys may rotate or be revoked earlier. A previously consented personal WARP profile can carry Shadowsocks when direct connections fail; the verified final exit remains the Shadowsocks provider. Successful connections schedule a best-effort live key refresh through the tunnel. WARP and VPN Gate stay available. Provider: https://www.vpnbook.com/freevpn/outline-vpn ; terms/privacy: https://www.vpnbook.com/contact (personal use; provider describes weekly deletion of connection IP/time logs).

## Android VLESS + REALITY import (1.8.0)

Choose network → VLESS + REALITY → Import vless:// key. One imported profile is stored in a separate Android-Keystore-encrypted no-backup slot; importing replaces only that VLESS profile. An existing profile can be selected again using Use imported REALITY server. The first connection after each import shows an independent server-privacy notice. No provider or free server subscription is included.

Supported: IPv4/public IPv4-resolving hostname endpoint, REALITY over TCP, UUID authentication, required SNI and X25519 public key, empty or up-to-eight-byte hexadecimal short ID, optional xtls-rprx-vision, chrome/firefox/safari/edge fingerprint. Unsupported query parameters/transports are rejected rather than silently downgraded; WebSocket, gRPC, XHTTP, subscriptions, IPv6 endpoints and alternative VLESS encryption are not included. The compatibility spx parameter is accepted but not used by sing-box. Server UUID/public-key material remains in encrypted storage and memory, not preferences, IPC or diagnostic files.

The isolated native engine is built with with_utls. VLESS uses its imported server directly, with full-tunnel routing and HTTPS DNS through VLESS. Connected requires a VPN-bound HTTPS trace with a public exit IP; country lookup then follows the existing tunneled lookup. This import mode does not silently fall back to WARP or another provider. A working, authorized access key is required for an actual connection test.

### Automatic public REALITY countries

VLESS country rows and Shadowsocks server rows also show a live TCP response sample with signal bars: green ≤150 ms, orange 151–300 ms, red >300 ms or unreachable. These are current-connection TCP samples, not authenticated VPN connectivity, mobile signal strength or download speed. VLESS samples up to two compatible candidates per visible country and displays the lower response; unavailable keys show Not tested. Results refresh when the picker is reopened or the section is refreshed, and closing the list cancels pending work.

The REALITY section also loads the fixed Au1rxx/free-vpn-subscriptions directory over verified HTTPS. Tap a country (flag/name), then Connect: the app downloads that country's feed and accepts only the strict TCP REALITY/Vision subset above. The country index covers all source protocols, so a listed country may have no compatible REALITY key at connection time. Auto tries SG, JP and HK in order; it is availability fallback, not a measured speed ranking. Connection attempts are bounded to six candidates and a three-minute retry budget (an in-flight directory request may finish after that budget). Failed manual-country candidates trigger one forced directory refresh before retrying remaining keys. Countries are directory classifications; the verified public exit may differ.

Country and key caches are encrypted, fresh for 15 minutes and usable offline for at most 24 hours. Public candidates are separate from vless_import: public selection/refresh never overwrites the imported key. The ＋ action imports a private key; Use imported key returns to it. Public mode has a separate first-use privacy notice because operators/logging policies are unknown. No public credentials are bundled in the APK, logged, sent over IPC or committed. Source: https://github.com/Au1rxx/free-vpn-subscriptions .


## Private Outline and Trojan keys

Android 1.11.3 and Windows 1.8.3 add encrypted, separate private Outline ss:// and
Trojan trojan:// imports on the VIP page. Managed device-bound VIP access remains
separate. Outline/Trojan keys are transferable and their provider enforces expiry
and allowance; they do not inherit K VPN managed device locking.

Trojan supports TLS over TCP with certificate verification, including trusted public
IP SAN certificates. Insecure TLS, plugins and unsupported transports are rejected.
Private endpoint addresses are rejected before connection and after DNS resolution.
VIP uses matching compact cards with paired Use/Import actions; Android landscape
uses two columns. Public VPNBook selection/import restrictions remain unchanged.


### Change network while connected

Android 1.12.4 and Windows 1.8.7 allow opening Choose network while connected. Browsing or cancelling keeps the current connection. Selecting a network (including existing VIP server choices) first disconnects the old tunnel, then saves the new choice. Tap Connect to start it; choosing alone never reconnects. New profile/key imports still require disconnecting first.


### Optional WARP → REALITY Auto mode

Android 1.13.0 and Windows 1.9.0 add Choose network → Auto · WARP → REALITY. WARP tries the saved endpoint and alternate UDP ports early; if it cannot verify, Auto tears it down and tries the existing public REALITY directory. The actual protocol is shown, while Auto stays selected. First use requires accepting the WARP/public-server notice. Disconnect cancels both attempts. This is connection-time fallback; it does not add MASQUE or continuous failover. [Behavior and validation](AUTO-MODE.md).
