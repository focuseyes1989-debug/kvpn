# Windows 1.14.1: Text-only dialog actions

Message, connection consent, error and update dialogs now use text actions without
filled button backgrounds or borders, matching Android. Hover, press and keyboard
focus feedback remain available. Escape and closing consent cancel the action.

# Windows 1.14.0: Android portrait layout

Home, Networks, VIP and Settings now share one window with a fixed bottom
navigation bar, sliding selection and page transitions. The Home screen uses the
Android-style capsule connect switch, blue loading ring at the off position,
green connected thumb, fixed status/location areas and glass traffic cards.

Networks expands countries inside one card with borderless rows and a single
scroll area. VIP keeps existing activation/import actions with distinct buttons;
Settings is a page with profile, appearance, update and startup controls. The
header has theme, speed-test and settings icons; the update bell appears only for
a newer release. The speed-test control downloads up to 8 MB through the current
Windows connection when requested.

The window is 360 × 740 logical pixels, clamped to the monitor work area and placed
bottom-right. Maximize stays disabled; close-to-tray and optional startup remain.
UI verification covered light/dark, three connection states, all four pages and
530/710-pixel content heights. All 36 existing encrypted profile/settings files
were unchanged. No new live VPN or speed benchmark was required for this UI change.

# Windows 1.13.0: managed VIP Psiphon

Manager 1.9.0 → Psiphon creates installation-bound kvip:// activation keys.
Import in VIP → Managed Psiphon → Import key, then Use Psiphon → Connect.
Creation-date expiry, total upload/download allowance, disable and device reset
are enforced on the VPS through the device-certificate gateway. The managed
backend has no public direct listener. Existing raw Psiphon imports remain
available in their separate card; they do not acquire Manager restrictions.

Existing profiles, signing identity, theme and other settings are kept. Do not
uninstall Android apps or delete Windows profile storage when updating.

# Windows 1.12.0: private VIP Psiphon

VIP → Psiphon → Import profile accepts your administrator's JSON file, raw server
entry or psiphon:// bundle. Choose Use Psiphon, then Connect. The imported profile
is encrypted with Windows DPAPI. The official pinned ConsoleClient is bundled;
no public Psiphon subscription or private server profile is included.

TCP and DNS use the private server. Other UDP is blocked, so some calls and games
may not work. Both the local proxy and Windows system HTTPS must verify the
expected private exit before Connected; the server IP stays hidden in K VPN.
Imported profiles have no Manager device lock, expiry or data allowance.
Existing WARP/VIP profiles, theme and settings are retained when updating.

# Windows 1.8.3: private Outline/Trojan and compact VIP cards

Private keys are imported from the VIP page, encrypted with Windows DPAPI, and
kept separate from public provider keys and managed VIP activation. Trojan TLS/TCP
requires a trusted certificate matching its DNS name or public IP SAN. No insecure
TLS option is accepted. Provider-side expiry/quota applies; no device lock is added
to transferable Outline/Trojan keys.

# K VPN for Windows

## Compact window and sign-in startup (Windows 1.7.4)

The main window is 360 × 560 logical pixels, with a smaller connection button and
compact spacing. Maximize and resizing are disabled; minimize and close-to-tray
remain available. Opening or restoring from the tray positions the app at the
bottom-right of the current monitor, respecting its taskbar and display scaling.
Display/work-area changes also reposition it.

Settings → Start with Windows enables or disables current-user sign-in startup.
This opens the app without connecting automatically or requesting administrator
permission. Startup is optional and off until enabled. Keep the extracted app in
a permanent folder; launching it from a moved/new folder refreshes an existing
startup registration. Windows Task Manager startup controls can still disable it.

## Soft Light Glass (Windows 1.7.4)

The desktop interface uses HyperOS-inspired frosted panels, layered glass rims and
pointer-following hover/press light over the multicolor K VPN palette and network
globe. The connection button retains its circular touch boundary and red/blue/green
states. Header icons remain borderless. Network/country rows, VIP details, imports
and update windows share the same light/dark material and slim scrollbars.
The network chooser uses one outer scroll range: country lists expand inline,
and the mouse wheel over a country row scrolls the complete chooser.

Only the app's own decorative wallpaper is blurred and cached. Foreground text,
keys, other applications and the desktop are never sampled. Blur is computed when
the viewport/theme changes; the connection spinner runs only while visible and
connecting. Existing profiles, VIP device identity, tray behavior and update flow
are retained. Idle connection hints and the VIP allowance caption are hidden; update
notifications are placed at the bottom.

For visual review alongside an already-running VPN, launch `K VPN.exe --ui-preview`.
This isolated preview does not acquire the normal app mutex, start a tunnel, save
theme/network choices, import keys or apply updates. Its connection/import controls
are inactive. Close it, then use the ordinary executable for normal connections.

## Private VIP access (Windows 1.7.0)

The crown shortcut opens the dedicated VIP Private Server page. Paste an
administrator-issued `kvip://` activation key, select the private server and review
the server notice before connecting. One key binds to one Windows installation's
non-exportable CNG identity; the server enforces expiry, combined data allowance,
enable/disable and device reset. The page shows access, expiry and usage. The
header indicates VIP entitlement independently of the selected VPN mode.
WARP and the existing free modes remain available. See [VIP client guide](../VIP-CLIENT-GUIDE.md).

The private administration companion and server tooling are not distributed in
this client repository/release. The Android-only QR scanner and VIP IP display
hiding are not included in the Windows interface.

Native WPF client for Windows 10/11 x64. Light is the default, with an icon-only theme switch, fixed-size 3D circular connect button, red/blue/green connection states, verified WARP / OpenVPN / Shadowsocks / VLESS status, duration, route, IP country, optional configuration import and per-PC encrypted profiles.

Extract the complete ZIP to a folder and open `K VPN.exe`. Click Connect, accept the Free WARP terms, and approve Windows UAC. Close or disconnect other VPNs first. Close (×) hides the window to the Windows system tray and keeps the VPN running. The tray K icon is green only while Connected and gray while disconnected, connecting or failed. Double-click the K tray icon (it may be under hidden icons) to reopen. Right-click it for Open, Connect/Disconnect, Check for updates and Exit. Only Exit, a real app shutdown or an update installation disconnects the owned tunnel. The first connection finds a public setup route, creates a personal WARP identity for this Windows user, then verifies it through the full-system tunnel before saving. Subsequent connections reuse it. Failed built-in profiles can be regenerated with a persistent 30-minute registration cooldown. Imported profiles are never replaced automatically.

Profiles are protected with Windows DPAPI CurrentUser in `%LOCALAPPDATA%\K VPN`. Private engine configuration is sent through standard input, not written to disk. The bundled engine hash is checked before launch. A Windows Job object closes the owned engine if the app exits unexpectedly. No always-on kill switch is claimed. Country lookup sends one request over the VPN to ipwho.is; its IP geolocation is an estimate. No developer telemetry.

Cloudflare WARP is an external service and third-party registration is best effort. Setup identities are intentionally public and used only for provisioning. K VPN is not affiliated with Cloudflare or SagerNet. Cloudflare terms: https://www.cloudflare.com/application/terms/ ; privacy: https://www.cloudflare.com/application/privacypolicy/ .

The Windows EXE currently has no commercial code-signing certificate. Do not bypass Windows security blocks; obtain a trusted signed build if your organization's policy requires one.

Build with the .NET 10 SDK: `powershell -File windows/build-windows.ps1`. The script downloads the pinned upstream engine and checks the official GitHub release digest. The Windows package is separate from Android APK releases. Run `K VPN.exe --self-test` to validate config schemas, profile parsing, DPAPI storage and engine process cleanup. It writes a summary beside the executable and makes no system-route changes.

Source: https://github.com/focuseyes1989-debug/kvpn/tree/main/windows


## Faster WARP discovery (Windows 1.6.1)

Automatic route discovery tries the saved endpoint's host on UDP port 500 first,
then the other port-500 candidates. The exact saved endpoint and 4500/2408/1701
fallbacks remain available. Successful endpoints are saved only after HTTPS WARP
verification succeeds through the local proxy and, for system VPN connections,
through the system tunnel.

One linked cancellation deadline covers engine startup and both checks: six
seconds per discovery attempt and twelve seconds per patient retry. Fast
discovery stops launching routes after sixty seconds; patient retries use the
remaining time in an eighty-four-second per-profile search window. Local
timeouts advance to the next route, while user cancellation propagates and
cleans up the owned engine. Windows network-access denials stop with an error
instead of repeating every route. DNS-only, community VPN, Tor, profile
registration and persistent keepalive behavior are unchanged.

These budgets apply to each profile search, not the whole first-time setup or
recovery flow; engine shutdown/OS cleanup can add time. Profile generation and
recovery still use their existing limits and retain the previous profile until
the replacement verifies. No connection-time guarantee is claimed.

Validation: the signed-hash-pinned engine, Release build and 136 self-checks
passed, including updater package extraction, route ordering/deduplication,
IPv6 endpoint preservation, shared proxy/system deadline expiry and user
cancellation. Live testing on 2026-12-13 verified the saved personal profile on
`188.114.99.1:500`: controller Connecting-to-Connected time was 0.937 seconds,
excluding the administrator approval prompt. The KVPN adapter was Up, a direct
system HTTPS trace returned `warp=on`, and independent HTTPS returned HTTP 200.
This is one measurement on the current network, not a connection-time guarantee.

## DNS-only mode (Windows 1.6.0)

Choose network → **1.1.1.1 · DNS only** to encrypt system DNS queries using Cloudflare DNS over HTTPS. Ordinary traffic keeps its original route and public IP. WARP remains independently selectable. DNS-only does not replace WARP/VPN for blocked sites. Apps with their own DNS can bypass this setting. Disconnect before changing modes.

A temporary TUN carries only synthetic DNS host routes; physical-adapter DNS settings are retained. Connected requires DNS and system resolution checks. Elevated live validation confirmed HTTPS connectivity, unchanged public IP and engine cleanup. See ../DNS-ONLY.md for details.

## In-app updates

Use Settings > Check for updates, or the version button at the bottom. The app checks the stable Windows release channel (not Android), shows the available version and download size, and offers Download & install. A quiet daily check can show an update banner.

The download is streamed with progress/cancellation, limited in size and verified against GitHub's SHA-256 digest. ZIP paths, allowed files and executable product/version are checked. A copy of the current app runs a hidden update helper outside the installation directory. It checks the published digest again, waits for the app to approve and exit (disconnecting its VPN), backs up only known application files, installs and restarts. Failed copying restores the old files; user profiles and preferences remain outside the installation directory. Windows may request UAC if the app folder is protected. No unverified update is executed. SHA-256 validation is source/transport integrity; it is not an Authenticode publisher signature.

The helper keeps its result and previous application files in `%LOCALAPPDATA%\K VPN\updates\<id>` for diagnostics/rollback. Versions 1.0.x need one manual upgrade to 1.1.0 or later before this feature is available.

## Free VPN country mode (Windows 1.2.0)

Click the network card, then select WARP or a country from the live VPN Gate directory. Country names, bundled flag icons and compatible-server counts are shown. Disconnect before changing networks. WARP remains the default and keeps its existing encrypted personal/imported profiles.

Free VPN uses public volunteer OpenVPN servers; it needs no VPS or paid account. Available countries and speeds vary. It tries up to five compatible servers in the selected country, without silently changing countries or falling back to WARP. Connected requires HTTPS egress verification through the proxy and Windows tunnel. The selected country describes the directory server location; displayed IP geolocation can differ. IPv6 is blocked for this IPv4 community mode and DNS is routed through the tunnel. Closing the app to tray continues working in either mode.

The first Free VPN connection asks for consent: VPN Gate keeps connection logs for at least three months and volunteer servers keep packet-header logs for at least two weeks. This is not a no-logs service. Policy: https://www.vpngate.net/en/about_abuse.aspx . The HTTPS directory is contacted directly before connection. Downloaded profiles are translated through an allowlist into in-memory engine JSON; scripts, plugins, local file paths and arbitrary directives are rejected.


## Auto Free VPN (Windows 1.3.0)

Choose Free VPN → Auto · Best available. The picker samples direct TCP response times and shows the local test time; click the status line to test again. Lower milliseconds means a quicker TCP response, not measured download throughput or a verified VPN handshake. At most two diversified servers in each of 20 countries are sampled, using six concurrent sockets and an eight-second deadline. UDP-only or untested endpoints are not marked slow. Auto ranks reachable samples first and uses directory scores when no sample is available. Connection rechecks candidates and tries up to five servers across countries; manually selected countries stay fixed. Connected still requires VPN and system egress verification. A dated public directory is bundled for API outages; volunteer server availability varies.

Country and Auto selections are applied immediately with one click; the picker then closes. This selects the mode/country only. Press Connect on the main screen to start the VPN. Keyboard users can confirm a highlighted row with Enter or Space.


## Windows 1.4.0 protocol picker

Choose network keeps WARP as one-click selection and adds collapsed, icon-only-chevron sections for VLESS + REALITY, VPNBook Shadowsocks and VPN Gate OpenVPN. Sections animate and show a circular loading indicator. Flags and country/server rows select immediately; no confirmation row or footer crowds the list. The theme follows the saved light/dark preference, and Windows reduced-animation settings are respected.

VLESS offers automatic public country feeds, availability-based Auto (SG/JP/HK), and a masked TCP REALITY key import with optional Vision. Public and imported keys stay separate. Strict parsing rejects unsupported transports, duplicate/unknown options and private endpoint addresses. Country classifications cover the upstream mixed-protocol directory, so some may have no compatible keys. Public operators/logging policies are unknown: https://github.com/Au1rxx/free-vpn-subscriptions . Imports replace only the VLESS import. Public mode uses at most six candidates with a three-minute retry budget; live keys refresh after failures.

VPNBook mode fetches its three supported public PL/CA Shadowsocks servers over HTTPS. Automatic or individual selection is available, plus optional current VPNBook key paste. A previously consented, saved personal WARP profile can carry Shadowsocks when direct access fails; DNS and final egress remain through Shadowsocks. A successful connection schedules a best-effort key refresh through the system tunnel. VPNBook describes personal use and weekly deletion of IP/time connection logs: https://www.vpnbook.com/contact .

Proxy keys and directory caches use separate DPAPI CurrentUser-encrypted files, with 15-minute freshness and at most 24-hour offline fallback. No public credentials are bundled or logged. WARP personal/imported/pending profiles and existing settings remain intact. Proxy Connected requires HTTPS through the local VPN proxy, matching HTTPS egress through the Windows system tunnel, and HTTPS access to an independent site. Country lookup then follows the existing tunneled lookup.

Country/server rows show TCP samples with signal bars: green ≤150 ms, orange 151–300 ms, red >300 ms/unreachable; unavailable keys show Not tested. These are current-connection reachability samples, not throughput or verified tunnel/authentication. Four bounded workers update loaded rows, and collapse/close cancels pending work. VLESS samples up to two candidates per country. Run --proxy-self-test to fetch public SS/SG REALITY candidates and verify isolated HTTPS without TUN/system-route changes; results contain country codes only, never keys.


## Tor mode (Windows 1.5.0, experimental)

Choose network → Tor · Automatic circuit → Connect. Review the Tor notice and
approve Windows UAC when requested. No account, access key or VPS is required.
Tor bootstrap percentage is shown. TCP and DNS go through Tor; other UDP is
rejected, so general UDP games/calls are unsupported. This does not include Tor
Browser's fingerprint protections, forced exit countries, Snowflake or obfs4.

On blocked networks an already-consented, saved personal WARP profile may carry
Tor relay traffic. The final exit remains Tor and the UI labels WARP transport.
Successful transport preference is remembered. Connected requires the official
Tor checker through both the local proxy and system tunnel, matching exit IPs,
and independent system HTTPS. Country lookup uses ipwho.is through Tor.

Tor 0.4.9.18 is extracted from the official expert bundle 16.0.4. Its archive digest
is pinned in `prepare-tor.ps1`, from the official Tor signed-build checksum list.
The statically linked Tor executable and its hash manifest are embedded in the
K VPN EXE. On use, they are extracted atomically to `%LOCALAPPDATA%/K VPN/tor-runtime`
and verified before launch. Tor config (including temporary loopback credentials)
is passed over standard input; Tor cache/guards persist privately in `tor-data`.
Both Tor and sing-box have kill-on-close Job guards. Exit/update disconnect both;
closing to the tray leaves them running. No always-on kill switch is promised.

The Windows ZIP retains the existing eight-file updater allowlist; Tor does not
add external executable entries that older update clients would reject. Tor and
static dependency licenses are appended to packaged THIRD-PARTY.txt. Windows 1.5.0 includes experimental Tor mode. The isolated Tor proxy test passed;
full-system Tor testing remains pending user notice/UAC approval.

`--self-test` adds Tor runtime/version and direct/WARP proxy/TUN schema checks.
`--tor-self-test` checks live Tor exit + HTTPS using an isolated local proxy only;
it does not alter Windows routes or saved preferences. Any existing system VPN
can carry that isolated test, so it alone is not proof of full-system Tor routing.

## First setup profile and route rotation (1.11.1)

First install tries the four bundled public setup identities across WARP endpoints rather than exhausting a full route search on one identity first. UDP 500 is prioritized, with 1701/4500/2408 included early. Registration runs only through a verified setup proxy. The new personal identity gets an independent route search and must verify WARP through both the proxy and Windows system route before becoming active.

An unverified personal identity is retained only in the encrypted pending slot for retry; public setup identities are never promoted. Existing personal/imported profiles keep their previous connection/recovery path. Standalone first setup has a 120-second search budget; Auto retains its existing 45-second WARP deadline. Cancellation and Windows network-access denial stop the attempt.

The explicit `--first-setup-proxy-test` diagnostic uses workspace DPAPI files and a local proxy, leaves system routes and production profile/settings files alone, and requires prior WARP consent. It does not validate full-system TUN behavior.

## ISP information (Windows 1.14.3)

Click ISP on Home to enable optional IPinfo lookups. The original provider is checked before connecting and may reflect an upstream router VPN. A separate VPN exit sample appears above Connect. Private VIP addresses stay hidden. Locations are approximate, and ms measures HTTPS request time. Refresh from the header. Settings → Appearance → Turn off ISP details clears the in-memory results. Only the enable preference persists.
