# Changelog

## Android 1.18.0

- Choose Auto, UDP or TCP under Networks → OpenVPN. Auto tries UDP first and falls back to TCP. Choose a country to keep the exit in that country, or choose Auto for automatic country selection.
- Show available UDP servers and TCP response times separately. Refresh the VPN Gate directory manually and see when a cached list is in use.
- Prioritize previously verified servers that are still listed. Retry alternative WARP routes when a personal WARP relay is enabled.
- Remove the arrows from the four direct network choices. Expandable sections keep their arrows.

VPN Gate uses volunteer servers that can log connections. Availability varies. A successful test does not guarantee the next connection will work.

## Windows 1.14.4

- Show original and VPN exit providers side by side above Connect. Enable ISP details from Home. IPinfo sees the public address used for each lookup. Turn off in Settings.
- Add a local network log with route attempts, connection timing, color-coded results and a clear button. Keep up to 80 entries in memory.
- Match the Android switch with a smaller power symbol, a blue spinner during setup and a green checkmark when connected.
- Rotate WARP setup profiles across multiple UDP 500 hosts and allow longer retries on slow networks.

## Android 1.17.10

- Show the original ISP and VPN exit provider side by side above Connect, including ASN, approximate location, IP and HTTPS timing. Private VIP exit addresses stay hidden.
- Enable ISP details from Home and tap the header provider to refresh. Optional IPinfo lookups use the public IP before connection and the exit IP through the VPN. Turn them off in Settings.
- Try different UDP 500 hosts and setup profiles earlier during first WARP setup. Allow longer retries on slow networks and show route diagnostics in the connection log.
- Keep the Connect switch in place as the connection status changes.

## Android 1.17.7

- Use official Google Material Light Mode, Dark Mode, Speed and Settings icons in the Home header.

- Highlight successful Connected text in green and failed/error events in red, with theme-aware contrast.

- Expand the connection timeline with setup/route/server attempt counters, Tor bootstrap progress, transport/relay, selected country, WARP UDP port and verified connection timing.
- Add INFO/RETRY/ERROR labels and safe error categories. Retain only numeric counters and allowlisted metadata, never raw endpoints, hostnames, keys or credentials. Keep elapsed time stable after an attempt finishes.

## Android 1.17.6

- Replace speed-test Refresh and Networks Recent glyphs with official Google Material Icons Refresh and History vector paths. Retain theme tint, click handling and accessibility labels; include the Apache-2.0 license.

## Android 1.17.5

- Place Choose Network below the compact Connect switch and above bottom navigation.

- Add Recent networks in the Networks header. Keep six distinct recently selected protocol/country/server references, newest first, with colored icons and a Clear recent action.
- Re-select a saved choice using the existing disconnect-before-switch flow. Import/managed slots are checked before disconnecting; normal connection-time validation and consent remain in place.
- Store selection references only, not private server addresses, profile keys, credentials or acceptance flags. Imported/profile entries refer to the current saved slot; public country/server availability may change.

## Android 1.17.4

- Group traffic counters and the network selector at the top. Fill the middle with the connection-status timeline and place a smaller 176×68 dp Connect switch beneath it; keep bottom navigation fixed.
- Keep up to 80 distinct status/phase events in memory, retained across page changes and rotation while the app process remains alive. Add Clear and follow new entries only when the log is already at the bottom.
- Store only fixed, safe status wording and protocol names in the timeline. Never retain raw engine text, profile keys, server addresses or access tokens.

## Android 1.17.3

- Replace the zoomed globe with a newly generated full-screen portrait VPN wallpaper: smooth Earth detail and fine network arcs, with a calm upper region for controls. Preserve aspect ratio with center-crop and theme tint; remove the old zoom and software blur.
- Package the 852×1846 wallpaper as a high-quality JPEG without resizing. Retain the generated PNG separately.
- Remove the Home scrolling container. Fit portrait spacing, status slots and cards to available inset-adjusted height while keeping navigation fixed. Compact screens omit the supplementary profile line and the shortest layout omits elapsed time.
- Verified Home at native Redmi size, 360×640 dp and 320×568 dp; existing profiles and selection actions retained.

## Android 1.17.2

- Match VIP Private Server to Networks with collapsed-by-default protocol cards, distinct colored icons and right-aligned animated chevrons.
- Keep key details, import, refresh and selection actions inside each expanded card. Distinguish managed Psiphon from the private Psiphon profile.

## Windows 1.14.1

- Use shared text-only actions for connection notices, messages, connection errors and update dialogs, matching Android. Preserve hover/press feedback, keyboard focus and cancellation; closing a connection notice never accepts it.
- Replace app-owned native message boxes with themed, scrollable message dialogs. Keep page buttons unchanged.

## Android 1.17.1

- Swipe left or right between Home, Networks, VIP and Settings using the existing direct page transition and selected navigation indicator.
- Keep vertical scrolling, system-edge gestures, text fields and the Connect switch independent; cancel touched rows before a page swipe to prevent accidental selection.
- Render message and import dialog actions as text with press feedback, without filled button backgrounds; preserve action handlers and accessible touch height.

## Windows 1.14.0

- Match Android portrait with a titleless Home header, capsule connect switch, left-position blue loading ring, right-position green connected thumb and anchored status/network/traffic areas.
- Add fixed Home, Networks, VIP and Settings navigation with a moving selection pill and direct animated page transitions inside the same window.
- Embed existing country and VIP actions as pages. Group expanded country rows into one glass container with borderless choices; match VIP action button colors and move settings into grouped cards.
- Add the matching header speed-test control and update-only notification bell; hide the old Home version/footer. Private VIP locations display the country without an IP placeholder row.
- Preserve device activation, profiles, close-to-tray, optional startup, bottom-right placement and disabled maximize. Use a 360×740 portrait window that clamps to the work area.
- Cancel background quality probes safely when leaving Networks. Respect disabled system animations and stop the loading animation when Home is hidden.
- 256 self-checks and 37 theme/state/page/dialog previews passed, including stable Home/control/navigation bounds at two content heights. Hashes of 36 existing encrypted profile/settings files were unchanged. No new live VPN or bandwidth benchmark is claimed.

## Android 1.17.0 and Windows 1.13.0

- Add managed Psiphon key activation to VIP, alongside the existing separate raw private-profile option. Manager 1.9.0 creates one-installation keys with creation-date expiry and combined upload/download allowance.
- Keep installation signing keys in Android Keystore / Windows CNG. Carry Psiphon OSSH through an authenticated loopback proxy and the existing pinned mutual-TLS gateway; managed backend credentials have no public direct listener.
- Match the VIP glass cards, add managed access/usage details and key import (including Android QR), preserve raw profiles and other transports, and refresh managed authorization while connected.
- Stop claiming Connected when the managed native transport is lost. The server enforces quota, expiry, disable and device reset independently of client polling.
- Validation: 43 server checks; Android live expected-exit/HTTPS, quota cut without overrun and restored Unlimited/Active cache; Windows rejection of a copied Android key, private proxy and administrator-approved full-system expected-exit/HTTPS browsing/upload with client/server counters. Existing WARP profiles and accumulated usage were retained. No general speed benchmark is claimed.
- Android keeps the existing signing identity and remains below the older updater's 100 MiB limit.

## Android 1.16.0 and Windows 1.12.0

- Add a private Psiphon section to VIP with Use Psiphon and Import profile actions matching the existing glass cards. Accept administrator-supplied JSON, raw server entries and psiphon:// bundles; store imports encrypted on the device.
- Use official pinned Psiphon runtimes and disable public server discovery. Keep Android's Go runtimes in separate private processes; guard the Windows child process and narrowly bypass its own VPS TCP transport to prevent routing loops.
- Route TCP and DNS through the private server, reject other UDP, verify the expected private exit before Connected, hide the server IP in the UI and retain existing WARP/VIP profiles and preferences.
- Imported Psiphon profiles do not have Manager device lock, expiry or data allowance. No private server credentials are embedded in either client release.
- Preserve the Android signing identity and keep its APK below the older updater's 100 MiB limit. Include Psiphon provenance, build preparation and license notices.
- Android: 127 JVM tests, release lint/build and Redmi live HTTPS/counter/reconnect checks passed. Two observed reconnects took about 2.0 and 1.8 seconds on the tested Wi-Fi; this is not a cross-network guarantee.
- Windows: 254 self-checks, private proxy verification and administrator-approved system TUN/expected-exit/HTTPS download and upload checks passed. No general speed benchmark is claimed.

## Android 1.15.3

- Slide one navigation selection pill between Home, Networks, VIP and Settings over 220ms, continuing movement across page replacement while keeping icons and captions fixed.
- Normalize navigation size, margins and system insets across all pages, orientations and themes.
- Display all four destinations in one Activity window, eliminating intermediate Home reconstruction and stacked picker windows.
- Animate content horizontally according to tab order; apply the same transition to header shortcuts and Back actions while keeping the background/navigation fixed.
- Suppress duplicate navigation requests, respect disabled system animations and restore selection/opacity/translation after interruption.
- 123 JVM tests, release lint/build and 32 Redmi presentation previews passed, including intermediate pill positions, exact navigation geometry and direct page transitions. Personal profiles and selected settings were retained; no new live tunnel or speed test was performed.

## Android 1.15.2

- Add Home, Networks, VIP and Settings navigation, with a dedicated Settings page and consistent light/dark page and dialog surfaces.
- Keep the connect button, status, network selector and Download/Upload cards anchored across connection-state changes in portrait and landscape.
- Simplify Choose Network into shared expandable containers with borderless country rows, aligned vector chevrons and existing signal/latency indicators.
- Show connection failures once per attempt in a themed dialog, preserve notice state and redact private server IPv4 addresses including sentence-ending punctuation.
- Replace the version footer with a header update-notification icon shown only for newer releases; manual checks remain in Settings.
- Match speed-test and message dialogs to the page palette. Existing VPN transports, speed-test routing and encrypted personal profiles remain unchanged.
- 123 JVM tests, release lint/build and 32 Redmi theme/orientation/state/dialog/settings/speed-test presentation previews passed. Bounds assertions confirm stable controls; profile and selected settings were retained. No new live tunnel or bandwidth measurement is claimed.

## Windows 1.11.2

- Match the phone connection screen with two soft-glass Download/Upload session-total cards, vector icons and one compact Not connected / Connecting / Connected status. Keep the 360×560 window layout.
- Read byte deltas from the app-owned KVPN or KVPN-Lightway adapter only; baseline persistent adapters, handle recreated/reset counters and retain final totals until the next connection. DNS-only/unknown traffic displays a dash rather than physical-interface totals.
- Show a themed connection-error dialog once per error episode, defer hidden-window errors until reopening, clear notices on cancel/retry and hide private VIP server addresses in dialog text.
- 237 self-checks and eight light/dark state/dialog render checks passed. No active full-system traffic session was available for live byte-counter validation.

## Windows 1.11.1

- First setup rotates all four public WARP setup identities per route, prioritizing UDP 500 with early 1701/4500/2408 choices. Register through a verified setup proxy, then independently verify the new personal profile through both its proxy and the Windows system route before making it active.
- Retain encrypted pending personal profiles for retry without another registration. Existing personal/imported profile connection and recovery paths remain unchanged. Preserve Auto mode's existing 45-second WARP deadline and Windows access-denied handling.
- 219 self-checks and isolated live proxy first-setup validation passed. A controlled failed initial candidate rotated to another setup identity, registered and verified a new personal identity and round-tripped workspace DPAPI storage in 5.62 seconds. Existing profile/settings file hashes were unchanged. Full-system fresh-install TUN and another ISP were not tested.

## Android 1.15.1

- First install rotates all four public setup identities across UDP routes, prioritizing port 500 and introducing 1701/4500/2408 early. Honor a manually selected endpoint.
- Register through a verified setup tunnel, then independently search routes for the newly generated personal identity. Save the personal profile only after HTTPS reports WARP; never promote a public setup profile.
- Bound first setup and registration, stop on cancellation, and retain the existing shorter Auto-mode WARP budget. Existing personal/imported profiles use their previous connection flow.
- 115 JVM tests and signed release/lint build passed. Redmi native-proxy first-setup coordinator test passed: controlled profile fallback, real registration and personal verification/isolated commit in 4.43 seconds; original profile slots retained. New phone/other ISP and full-system fresh-install TUN are not claimed tested.

### Managed OpenVPN UDP included in Android 1.15.1 (also released in Windows 1.11.1)

- Add a separate managed OpenVPN UDP activation slot alongside the existing transferable certificate-profile import. Manager 1.8.0 can create one-installation keys with creation-date expiry and combined lifetime upload/download allowance.
- Use pinned device mTLS for memory-only native UDP credentials and periodic authorization; native traffic remains UDP. The server management agent meters usage and cuts disabled, expired, reset or quota-exhausted sessions. Allowance sampling is approximate and can permit a small overshoot.
- Preserve existing encrypted VIP/WARP profiles, settings and legacy `.ovpn` import. Android managed import supports paste and QR.
- Real Redmi managed UDP connection, HTTPS, heartbeat and usage checks passed. Windows isolated UDP HTTPS and live server disable/expiry/quota cuts passed. Full-system Windows managed UDP was not live-tested. See PRIVATE-OPENVPN.md.

## Android 1.14.0 / Windows 1.10.0

- Add VIP private OpenVPN UDP profile import with encrypted credential storage, per-client tls-crypt-v2 support, strict server certificate/name checks and hidden server address in the UI. Copyable certificate profiles do not provide Manager device locks or allowances.
- Redmi private UDP reconnect benchmark: 3/3 passed in 1.77–2.77 seconds; Cloudflare quick samples measured 8.59–11.30 Mbps down and 3.22–8.98 Mbps up. These are current-network samples, not long-term reliability or throughput improvement claims.
- Android: 105 JVM tests, release build/lint and real private UDP connection checks passed. Windows: 201 self-checks and isolated native UDP HTTPS validation passed; full-system Windows private UDP connectivity was not live-tested.

### Auto mode and WARP route improvements

- Prefer the last verified WARP endpoint and introduce alternate UDP ports early in route discovery.
- Add opt-in Auto mode: attempt WARP, stop its tunnel on failure, then connect through the existing public VLESS + REALITY directory using the last REALITY country or Auto defaults.
- Keep Auto selected while separately displaying the actual active protocol. Require a first-use WARP/public-provider notice, preserve profiles and VIP keys, and cancel the entire attempt on Disconnect.
- Bound Auto WARP discovery and avoid repeated existing-profile recovery before fallback. Known Windows engine access denial does not trigger provider fallback.
- Android: 102 JVM tests and real Redmi Auto WARP/controlled REALITY-fallback checks passed; exact original profile/route setting restored after testing. Windows: Release publish and 177 self-checks passed. The unavailable WARP-blocked ISP and live Windows Auto connectivity are not claimed tested.

## Android 1.12.4 / Windows 1.8.7

- Open Choose network while connected. Browsing or cancelling keeps the active VPN connected.
- Selecting a network or an existing VIP server disconnects the active tunnel first, then saves the new selection. Connect remains an explicit action; selecting a network does not automatically reconnect.
- Android waits for the native service to confirm teardown before changing preferences and ignores repeated taps while a selection is pending. Preserve encrypted profiles, VIP activation and settings.
- Android: 96 JVM tests passed; release build and lint completed with no lint errors (54 warnings). On the connected Redmi, DNS-only and WARP were both verified; connected DNS → WARP and WARP → DNS selection/teardown passed, including chooser cancellation, no automatic reconnect, old VPN interface removal and retained personal profile identity.
- Windows: Release build passed with no compiler warnings/errors; 177 self-checks passed, including final ZIP updater extraction. The connected Windows UI flow has not been live-tested for this change.

## Windows 1.8.6

- Verify a bounded set of personal WARP routes before starting Tor via WARP, preferring UDP 500 while retaining the saved endpoint as a fallback. Keep the saved profile and device identity unchanged.
- Allow Tor HTTPS verification requests up to 25 seconds within the existing shared 45-second deadline. Preserve verified Tor proxy/system exit checks, TCP/DNS routing and UDP rejection.
- Add explicit direct/via-WARP speed diagnostics and a system-TUN validation path using existing consent, with process cleanup and original settings restored afterward.
- Validate with 176 regression checks and live PC tests. One elevated sample measured direct Tor at 4.82/1.62 Mbps and Tor via WARP at 8.47/1.60 Mbps down/up. These samples do not establish a before/after throughput increase.


## Android 1.12.3

- Give all VIP protocol actions a consistent blue button style, distinct from lightly bordered translucent cards, in light and dark themes.
- Improve the direct Tor relay bridge with bounded capacity for 16 bidirectional connections, 64 KiB transfer buffers and TCP_NODELAY. Preserve uploads after the remote download direction closes cleanly.
- Keep Tor routing, consent, authentication and WARP fallback behavior unchanged. The Java bridge changes apply to direct Tor, not the native WARP relay listener.
- Validate exact payloads after half-close and ten concurrent bidirectional relays. On the tested phone/Wi-Fi, direct Tor timed out at 4%; Tor via WARP verified and completed the same Cloudflare download/upload benchmark. This is not evidence of a throughput increase.
- Preserve profiles, settings and existing VIP device identity across the signed update.


## Android 1.12.0 / Windows 1.8.5

- Add managed Lightway TCP to the dedicated VIP page, with separate encrypted activation storage. Existing VIP, WARP and other profiles remain available.
- Authenticate each installation through the device-bound private gateway; enforce expiry, combined data allowance and administrator controls on the server.
- Verify native Lightway and routed HTTPS before Connected; expose transfer counters and clean up the tunnel on disconnect.
- Android supports paste/QR import and hardware-backed, non-exportable identity where available. Windows retains the existing eight-file update package.
- Include hash-pinned official Lightway runtimes and license notices.


## Android 1.10.3 (2026-12-14)

- Add HyperOS-inspired Soft Light Glass surfaces, cached wallpaper blur, edge reflections and touch highlights across the Android UI.
- Replace the blue wave with the launcher icon's cyan/blue/purple/pink/orange palette while retaining the decorative network globe.
- Keep icon-only header controls, capsule-only connection hit testing and the red/blue/green connection states.
- Remove the idle connection hint and VIP managed-allowance caption; move update notifications to the bottom footer in both orientations.
- Preserve existing profiles, VIP device access and settings across the signed update.

## Windows 1.5.0 (2026-12-12)

- Add one-click Tor selection, bootstrap progress, Tor-verified status and IP country display alongside existing VPN modes.
- Route TCP/DNS through Tor; reject unsupported UDP. Verify official Tor exit through proxy and system, matching exit IPs and independent system HTTPS before Connected.
- Offer automatic transport fallback through an existing, separately consented personal WARP profile; preserve all other profiles, theme, tray and updater behavior.
- Embed hash-pinned Tor 0.4.9.18, guard both processes with Jobs and preserve the updater's eight-file package format. Include Tor/component notices.


## Android 1.8.2 (2026-12-12)

- Add a direct-select Tor row with an original onion-style vector icon; retain WARP, OpenVPN, Shadowsocks and REALITY selections and profiles.
- Embed checksum-pinned Tor Android 0.4.9.18.1 native libraries, compiling its Java wrapper with the existing Android 35/JDK 17 toolchain and a documented Android 8 FileObserver compatibility change.
- Route TCP and DNS through Tor; reject other UDP, with no direct app-traffic fallback. Show bootstrap percentage and verify the official Tor exit checker plus independent HTTPS before Connected.
- On blocked networks, an already-consented personal WARP profile can carry Tor relay traffic. The UI identifies the transport and still requires a verified Tor exit. Remember a successfully verified transport for later connections.
- Keep Tor data private and exclude it from app backups; package upstream licenses. This experiment supports arm64, ARMv7 and x86_64; 32-bit x86 is excluded because upstream supplies no native Tor library for it.


## Earlier local previews (included in Android 1.8.2 / Windows 1.5.0)

- Android: show actual routed download/upload totals for OpenVPN, Shadowsocks and VLESS using native byte counters and protected IPC, retaining WARP counters.

- Add a shared transparent globe/network background illustration with theme-specific opacity and faded edges.
- Blend the image with combined radial and vertical opacity gradients so its center stays visible and edges fade into the theme surface.
- Keep artwork decorative, outside touch/accessibility handling, with responsive Android portrait/landscape placement.

## Windows 1.4.0 (2026-12-12)

- Add automatic public REALITY country selection and masked private-key import, plus VPNBook Shadowsocks with optional personal WARP transport.
- Encrypt proxy imports/cache separately with DPAPI and verify proxy/system HTTPS egress before Connected.
- Replace network selection with compact animated protocol sections, vector icons, circular loading and color-coded TCP ms/signal samples; retain WARP, OpenVPN, themes, tray and updater.


## Android 1.8.0 (2026-12-12)

- Add automatic public REALITY country selection, availability-based Auto, bounded server retries and encrypted directory/key caching; retain private key import separately.

- Add encrypted single-profile VLESS + REALITY TCP key import with optional Vision, isolated native uTLS support and VPN-bound HTTPS verification.
- Keep WARP as one-tap selection; add inline collapsible Shadowsocks/OpenVPN sections, vector icons and animated chevrons without Show/Hide text.

- Add free VPNBook Shadowsocks server selection alongside WARP and VPN Gate.
- Refresh public keys over strict HTTPS, validate supported AEAD profiles and cache keys encrypted for at most 24 hours. No provider keys are bundled in source/APK.
- Keep provider consent separate; verify HTTPS egress through the owned VPN network before Connected.
- Carry Shadowsocks over a previously consented personal WARP profile when direct access fails; verify the final provider exit and refresh public keys while connected.
- Reuse the isolated native process and retain all WARP/profile/settings storage.
- Add colored TCP response samples/signal bars for public REALITY countries and Shadowsocks servers.
- Fix latency-row tooltips consuming country-selection taps; name and ms areas both select immediately.

## Android 1.7.5 (2026-12-11)

- Replace the network-picker loading bar with a centered circular spinner in theme-aware blue.


- Replace the circular connection control with a large pill switch, animated thumb and thumb-centered loading indicator.
- Keep light red disconnected, blue connecting and green verified-connected states in light/dark themes.
- Restrict touch hits to the visible capsule and expose switch accessibility semantics.

## Android 1.7.3 (2026-12-11)

- Use a full-screen, system-inset-aware network picker with no WARP/Free VPN section headings.
- Keep a compact WARP option row and maximize country space with one portrait column and adaptive landscape columns.
- Reopen the picker in the updated layout on rotation; retain single-tap selection, TCP colors and signal bars.

## Android 1.7.2 / Windows 1.3.2 (2026-12-11)

- Color country TCP samples green up to 150 ms, orange from 151–300 ms and red above 300 ms.
- Add matching signal bars; distinguish untested samples in gray and failed TCP reachability in red text.
- Keep server counts muted and use light/dark theme contrast colors. Icons describe TCP response samples, not cellular signal strength.

## Android 1.7.1 / Windows 1.3.1 (2026-12-11)

- Add Auto Free VPN selection, direct TCP response samples by country, check times and retest. These samples do not measure VPN throughput or guarantee VPN handshakes.
- Re-rank candidates on Connect. Auto can retry across countries; manual selections stay within their country. Connected still requires tunneled egress verification.
- Expand country lists by removing the picker footer text and confirmation button. A single country/Auto tap or click saves the selection and closes the picker; it does not start a connection.
- Keep Windows refresh/preselection from committing choices automatically; support keyboard Enter/Space.
- Add a dated public directory fallback on Windows when the live API is unavailable.
- Add a compact, inset-aware two-column Android landscape screen and rebuild presentation on rotation without restarting the VPN.
- Remove the Android in-app header title/logo and align the themed network picker's section titles, loading and country rows.
- Preserve WARP, profile storage, preferences, themes, tray behavior and resumable verified updates.

## Android 1.6.6 / Windows 1.2.4 (2026-12-11)

- Retain interrupted update downloads and retry up to four attempts using validated HTTP byte ranges.
- Resume saved progress when Download & install is retried; restart safely if the server ignores ranges.
- Increase Android read timeout to two minutes and Windows total download budget to one hour, with a two-minute idle timeout.
- Keep complete-file SHA-256 and package/executable identity checks before installation.

## Windows 1.2.3

- Compact network card and country picker with rounded rows, aligned flags and server counts.
- Show an animated loading indicator while fetching countries; cancel the request when the dialog closes.
- Use theme-aware card, text, FREE badge, loading and action colors in light and dark modes.

## Windows 1.2.2

- Show the green K system-tray icon only while Connected; use gray for disconnected, connecting and failed states.

## Android 1.6.5 (2026-12-11)

- Add country names and Android flag icons for Free VPN Gate, alongside existing WARP/profile/recovery controls.
- Validate public OpenVPN profiles, diversify same-country candidates and cache dated server lists for blocked directory APIs.
- Use a consented personal WARP profile as transport when direct community connections fail; verify the final community VPN exit.
- Isolate the native community engine in a separate process from the original WireGuard backend and protect internal status/control messages with a signature permission.
- Preserve WARP profiles, route selection, recovery, statistics, themes and update signing identity.
- Add bounded connection wake locks and stop them after connection, cancellation or failure.
- Keep native configurations in memory, route DNS through the tunnel and block community IPv6 egress.

## Windows 1.2.1

- Stop sending username/password for certificate-only VPN Gate profiles.
- Disable interface binding for non-TUN proxy tests; retain loop prevention for elevated full-system connections.
- Classify network access failures without assuming every socket denial is a firewall block.
- Write a minimal local connection-status snapshot (state/mode/country/error category; no keys, profiles or VPN IP).

## Windows 1.2.0

- Add WARP / Free VPN mode selection with live VPN Gate countries, embedded flags and server counts.
- Keep personal/imported WARP profiles and existing recovery, tray and update flows.
- Translate strictly supported OpenVPN profiles in memory; reject scripts, plugins and local endpoints.
- Retry up to five servers within the chosen country and verify HTTPS proxy/system egress before Connected.
- Add first-use community logging consent, IPv4-only community DNS and IPv6 blocking.


## Windows 1.1.1

- Close (×) hides the window to the system tray while preserving its VPN connection and monitoring.
- Add tray Open, Connect/Disconnect, Check for updates and explicit Exit actions with connection status.
- Restore the hidden window from the tray or a second same-permission launch.
- Exit, Windows session shutdown, UAC restart and update installation still perform real cleanup.
- Stop loading-animation timers while the window is hidden.

## Windows 1.1.0

- Add Windows-only update checks from Settings, the version button and a quiet daily update banner.
- Download with progress/cancellation and verify official source, size, SHA-256, archive paths, required files and executable identity/version.
- Apply updates after app shutdown with a revalidating helper, application-file backups and rollback on copy failure, then restart.
- Keep encrypted profiles and settings; request Windows elevation only when the installation folder requires it.

## Windows 1.0.1

- Replace theme/settings font glyphs with matching 20 px outline vectors in compact 36 px icon-only buttons.
- Remove permanent white button tiles; retain hover, pressed and keyboard focus feedback.
- Update sun/moon tooltips and accessible names with the selected theme.
- Embed and explicitly set the K application/window icon for native title bars.

## Windows 1.0.0

- Native Windows 10/11 x64 client with light/dark appearance and a fixed-size 3D red/blue/green power button.
- Bundle a pinned, checksum-verified sing-box engine for full-system WireGuard/WARP, with DNS routing and reserved-byte support.
- Provision a unique Windows identity via setup WARP; encrypt personal/imported/pending profiles with DPAPI.
- Verify WARP through both the engine proxy and full-system tunnel before showing Connected.
- Support configuration import, built-in profile recovery, pending-profile retries, UAC elevation, country/IP and duration.
- Send configuration over standard input and close the owned engine with a Windows Job object on app exit.

## 1.5.4

- Add a raised 3D power button with directional surface shading, upper highlight and soft shadow.
- Preserve the fixed 184 dp diameter, circular hit area and red/blue/green states.

## 1.5.3

- Use the same smaller 184 dp power button diameter in idle, connecting and connected states (clamped on narrow windows).
- Reserve location space and stabilize supporting text heights to avoid state-driven button resizing.
- Accept pointer presses only inside the visible circle, canceling gestures released outside it.

## 1.5.2

- Use a soft red button fill and red icon/border before connection.
- Keep the button-edge loading ring blue and verified connection green.
- Match the status chip and K badge to the three connection states in both themes.

## 1.5.1

- Remove the separate rings outside the power button in every state.
- Place the rotating blue loading ring directly on the button border.
- Use blue loading accents in both themes, while connected stays green.

## 1.5.0

- Default to a native Android light theme with optional dark mode.
- Add an icon-only sun/moon theme switch with accessible labels, tooltips, native ripple and 48 dp touch targets.
- Remember theme selection across app launches without restarting the VPN service.
- Match system bar icon contrast, dialogs, inputs, cards and power control to the selected theme.

## 1.4.0

- Automatically recover failing or unreadable built-in personal profiles when connecting.
- Verify a setup tunnel, create at most one replacement, verify its tunnel and save only after success.
- Keep saved profiles on failure or cancellation; never automatically replace imported configurations.
- Persist a 30-minute cooldown between recovery registration attempts.
- Save first-use identities only after their own connection is verified.

## 1.3.1

- Compact the phone dashboard with a single-line heading and smaller card spacing.
- Size the power control to the available height so status, country/IP, statistics and update access fit together.
- Retain scrolling as an accessibility fallback for unusually large fonts or short windows.

## 1.3.0

- Show the VPN public IP, estimated country and country flag after connecting.
- Look up the exit IP through the VPN without delaying connection; lookup failure does not disconnect it.
- Generate flag icons offline and hide location when disconnected.
- Explain the ipwho.is lookup in About and privacy information.

## 1.2.1

- Hide both outer rings when connected, keeping the green power button and its border.
- Keep the rotating full-circle loading ring while connecting.

## 1.2.0

- Check for stable GitHub updates in the app, with an optional update banner and user-approved APK installation.
- Validate update source, version, SHA-256, package name and signing certificate before opening Android's installer.
- Turn the in-app K badge, power icon and verified status green when connected.
- Draw a complete outer circle in connected and connecting states, with a rotating gradient during connection.
- Explain the three first-use setup stages and why saved-profile reconnects are faster.

Validation: 13 JVM tests, Android lint, signed APK checks and handset visual/connection checks. The update-installer integration check is recorded in TESTING.md.

## 1.1.0

- Built-in Free WARP: connect without manually importing a configuration.
- Create and encrypt a separate WARP identity for each device on first use, using dedicated temporary setup routes.
- Keep optional imported configurations separate from the built-in personal profile.
- Try up to 32 WARP address/port combinations and remember the last verified endpoint.
- Verify actual WARP access over HTTPS before showing Connected.
- Include live transfer counters, a disconnect notification, and K branding.

Validation: signed Android release, eight JVM tests, Android lint, APK signature/alignment checks, and physical-device built-in provisioning and WARP connectivity checks. Additional Android instrumentation tests compile but were not executed because the handset rejected their test APK installation.
