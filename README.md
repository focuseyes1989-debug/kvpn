# K VPN

Windows desktop app: **Windows 1.2.1**, Windows 10/11 x64. See [Windows build and usage](windows/README.md). The Android and Windows release channels are separate.

Native Android app with K branding, one connect button, built-in Free WARP, optional configuration import and real tunnel byte counters. Current release: **1.7.2**. Android 8.0/API 26 or newer.

Download the signed APK from [GitHub Releases](https://github.com/focuseyes1989-debug/kvpn/releases/latest).

Download page: **https://focuseyes1989-debug.github.io/kvpn/**. Its static source is in `docs/`; the download button checks GitHub for the latest APK and retains a working v1.7.2 fallback if the API is unavailable.

## Ready-made use

1. Install `dist/K-VPN-1.7.2.apk`.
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

### Automatic built-in profile recovery

On Connect, after eight failed route attempts (or after all routes when fewer are enabled), a saved built-in profile gets one recovery attempt. Unreadable built-in profiles also enter recovery. The app tries the four bundled setup identities on the saved endpoint and known fallback, registers at most one new personal identity only after setup WARP verification, verifies the new tunnel, and then atomically saves it. Failures/cancellation preserve the previous stored identity. Registration attempts have a persistent 30-minute cooldown. Imported profiles are never automatically replaced. Recovery requires an accessible setup route and registration API; it cannot overcome a network that blocks all WARP traffic. No continuous background profile regeneration is performed.

### Appearance

Light is the default regardless of the phone dark-mode preference. Tap the moon/sun icon in the header to change theme; the choice is saved locally. The app uses Android native dialogs, input controls and touch feedback, and adjusts status/navigation bar icon contrast to its theme. Theme changes recreate the screen without restarting the VPN service.


## Android Free VPN mode

Tap the network card to choose WARP (automatic location) or Free VPN (live VPN Gate countries with flags). Disconnect before changing modes. WARP retains its encrypted personal/imported slots and recovery. Free VPN uses a separate-process Android VpnService, certificate-only OpenVPN and same-country candidates. If you have already accepted and set up WARP, that personal profile can carry the community connection on blocked networks. The final exit remains the selected community VPN; it never silently changes countries.

Free VPN asks for community logging consent before its first connection. VPN Gate logs connections for 3+ months and volunteer servers retain packet-header logs for 2+ weeks. Country availability, speed and IP geolocation can change. It is not a no-logs service. The country picker tries the live directory with a deadline, then a dated cache; connecting uses the validated cached list without waiting on a blocked API. Public directory caches are shared atomically between the UI and VPN processes. IP-country lookup goes through the VPN. DNS is tunneled, community IPv6 egress is blocked, and HTTPS verification is explicitly bound to the app-owned Android VPN network. Reconnect if the underlying Wi-Fi/mobile network changes. Traffic counters are unavailable in this community mode.

Build the native AAR as documented in android-engine/README.md, copy it into app/libs/, then run build-apk.ps1. This combined Android build is GPL-3.0-or-later; source and notices are included. Physical-device tests verified Japan Free VPN, WARP, and Japan → WARP → Japan switching. Free VPN uses signature-protected internal control and status messages; no profile key is sent over IPC.


Android 1.7.2 and Windows 1.3.2 add Free VPN Auto selection, country TCP-response samples and immediate country selection with a single tap/click. Samples are not VPN throughput tests. Android also includes a compact two-column landscape screen and an icon-only header. WARP and existing profiles remain available.
