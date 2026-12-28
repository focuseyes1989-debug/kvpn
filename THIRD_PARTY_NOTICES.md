# Third-party notices

## Google Material Icons

The Refresh, History, Light Mode, Dark Mode, Speed and Settings icons are from
Google Material Design Icons, licensed
under Apache License 2.0. The official 24px SVG paths were converted to Android
VectorDrawable resources; color is controlled by the app theme.
Source: https://github.com/google/material-design-icons
The full license is included in APK assets as Material-Icons-LICENSE.txt.

## VIP QR scanning and activation display

ZXing Android Embedded 4.3.0 (Copyright 2012-2022 ZXing authors, Journey Mobile)
and ZXing Core 3.5.4 (Copyright ZXing authors) are used under Apache License 2.0.
Sources: https://github.com/journeyapps/zxing-android-embedded and
https://github.com/zxing/zxing . Notices and the full license are in the APK assets.
QR camera processing and encoding run locally; scanned keys require Import confirmation.
The camera activity additionally uses AndroidX Core 1.15.0 (Google/Android Open
Source Project, Apache License 2.0), compatible with this project's compile SDK 35:
https://developer.android.com/jetpack/androidx/releases/core .

Android Tor mode uses Guardian Project `info.guardianproject:tor-android:0.4.9.18.1`, including the C Tor native runtime and Java control library. Source: https://github.com/guardianproject/tor-android and https://gitlab.com/torproject/tor . Upstream BSD and component license notices are bundled as `app/src/main/assets/Tor-Android-LICENSE.txt` and `Tor-LICENSE.txt` and can be opened in Settings → About → Licenses. AndroidX LocalBroadcastManager is Apache-2.0 licensed. The Tor name is used descriptively; K VPN is independent of the Tor Project. No Tor logo is included.

Public REALITY mode fetches bounded country classifications and keys from https://github.com/Au1rxx/free-vpn-subscriptions at runtime. This independent directory does not operate the listed servers or guarantee their privacy, country accuracy or availability. Subscription content is parsed and validated as data, never executed.

K VPN uses the WireGuard Android embeddable tunnel library, version 1.0.20260102.

Copyright © 2017–2025 WireGuard LLC. The Java tunnel/config/crypto library is distributed under Apache License 2.0. Source and notices: https://git.zx2c4.com/wireguard-android/ and https://github.com/WireGuard/wireguard-android . The bundled wireguard-go native implementation is MIT licensed; the Go runtime and its standard library are BSD licensed. Native components and transitive libraries retain their respective copyright and license notices.

AndroidX Annotation/Collection and Android core-library desugaring are Apache-2.0 licensed. OpenJDK-derived desugaring components may contain GPL-2.0 with the Classpath Exception and other upstream notices. Gradle Wrapper is Apache-2.0 licensed. JUnit 4, used only for tests and not packaged in the APK, is EPL-1.0 licensed.

Original source locations:

- https://git.zx2c4.com/wireguard-android/
- https://git.zx2c4.com/wireguard-go/
- https://go.dev/LICENSE
- https://android.googlesource.com/platform/frameworks/support/
- https://github.com/google/desugar_jdk_libs
- https://github.com/gradle/gradle
- https://github.com/junit-team/junit4

Cloudflare WARP and WireGuard are names of their respective owners. K VPN is an independent client. No Cloudflare logo or 1.1.1.1 artwork is included.


Android Free VPN uses sing-box 1.14.8 (GPL-3.0-or-later), pinned to upstream commit b5576563db0e9cd475f2140d40c269e99dab0085, with a small GPL Android platform bridge under android-engine/. Source: https://github.com/SagerNet/sing-box/tree/v1.14.8 . The combined Android application is distributed under GPL-3.0-or-later; see LICENSES/GPL-3.0.txt. Go runtime, gVisor and other engine dependencies retain their upstream licenses. Native engine build uses github.com/sagernet/gomobile v0.1.12. Corresponding bridge source, module manifest and build workflow are included in this repository. VPN Gate provides a public volunteer server directory, not a no-logs service: https://www.vpngate.net/en/about_abuse.aspx . Country flags are offline Unicode regional-indicator pairs rendered by Android.

Android provider HTTP requests additionally use OkHttp 4.12.0 (Square), Okio 3.6.0 (Square) and Kotlin standard libraries (JetBrains), under Apache License 2.0. The full license is included in LICENSES/Apache-2.0.txt and the Android APK assets. TLS certificate/hostname validation remains enabled. These libraries do not supply VPN servers.

VPNBook is an independent public Shadowsocks provider, not the Outline Foundation or Cloudflare. Its public directory is fetched at runtime and keys are not included in the application distribution. Service terms and availability belong to VPNBook: https://www.vpnbook.com/freevpn/outline-vpn and https://www.vpnbook.com/contact .

Android REALITY client support additionally enables the pinned engine's uTLS implementation (github.com/metacubex/utls v1.9.0-alpha.1). Upstream source and licensing: https://github.com/MetaCubeX/utls/tree/v1.9.0-alpha.1 . The resolved module checksums are included in android-engine/go.sum. Imported VLESS servers are supplied by users, not by K VPN.


Windows Tor mode uses the statically linked Tor 0.4.9.18 executable from the official Tor expert bundle 16.0.4 (Windows x86_64). Archive SHA-256: a604c095282582fb7a466a47c945715f0ea148cbe8bbfe71a070970c702dbbd9, from https://dist.torproject.org/torbrowser/16.0.4/sha256sums-signed-build.txt . `windows/prepare-tor.ps1` verifies the archive before extracting the runtime; the per-file hash manifest is embedded in the Windows EXE and checked on use. Tor, libevent, OpenSSL and zlib notices from the verified bundle are appended to packaged THIRD-PARTY.txt. No transport helper, browser or Tor logo is bundled. Source: https://gitlab.torproject.org/tpo/core/tor .


Private VIP Psiphon uses Psiphon tunnel-core (GPL-3.0) from https://github.com/Psiphon-Labs/psiphon-tunnel-core . Android PsiphonTunnel 2.0.44 and its pinned AAR hash are documented in psiphon/artifact.properties. The Windows ConsoleClient comes from Psiphon-Labs/psiphon-tunnel-core-binaries commit 5ef8dc79dc7cb19b0db998bbe6c595e856f49439, with SHA-256 1e211bdd7a584faa9f9bad345595ed57249e6b867d17bb5da4c70a6f0e041db4. Original Go/component licenses remain applicable; Psiphon notices and GPL text are shipped with the clients. K VPN connects only to an administrator-imported private server entry, disables public Psiphon server discovery and is independent of Psiphon Inc. See psiphon/README.md for source, process isolation and runtime preparation.
