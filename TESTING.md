# K VPN 1.2.0 validation

Windows 1.5.0 Tor preview: Release publish completed with zero compiler warnings/errors. Final package `dist/K-VPN-Windows-1.5.0-x64.zip` comes from the `1.5.0-final` output folder. 113 self-checks passed, including runtime hash/version, native Tor direct/WARP proxy/TUN schemas, DNS final-route and UDP reject rules, existing VPN checks and actual final ZIP extraction with the unchanged updater allowlist. The official 16.0.4 Tor expert archive was checked against its pinned official SHA-256; extracted Tor executable digest is 67a4e82af0ff88e04d0cda06d185ce9f140001f182d485295f6e0442925abf43. Tor configuration over stdin was separately verified with `--verify-config`.

An isolated `--tor-self-test` passed on the current PC connection: the official checker identified a Tor exit and example.com HTTPS succeeded. It made no system-route or preference changes and both owned child processes were cleaned up. Full-system Tor verification awaits the user selecting Tor and accepting the app notice/UAC in the open v1.5.0 preview. That running preview differs from the final package only in idle Tor wording and build/provenance refinements; transport logic is identical. No full-system success, WARP-carried Tor success, public release or website-link change is claimed by the isolated test.


Android 1.8.2 Tor experiment (12 December 2026): signed release/instrumentation builds and lint passed (0 errors, 20 warnings); 65 JVM tests passed. Tor native AAR SHA-256 is pinned before JNI extraction; app certificate matches the existing release certificate. The in-place update retained settings and profiles. The official Java wrapper is compiled with JDK 17; its FileObserver constructor has the documented Android 8 compatibility change. Unsupported 32-bit x86 is filtered out; arm64, ARMv7 and x86_64 libraries are packaged.

On the physical phone's current Wi-Fi, direct Tor repeatedly stayed at 4% and the bounded 2-minute trial failed (122.480 seconds); direct Tor is not claimed working on this network. Existing, separately consented personal WARP transport then passed in 29.780 seconds: check.torproject.org identified a Tor exit, a separate example.com HTTPS request returned 200, and positive native counters reached the main process. A subsequent full connect → disconnect → reconnect test passed in 40.831 seconds, requiring the owned TUN address to disappear after disconnect and re-verifying Tor/HTTPS after reconnect. The instrumentation fixture now waits for application startup and starts the foreground activity before using its controller; it never grants VPN permission or sets Tor consent.

After removing the helper APK, the ordinary Connect control was tapped and the real app reached TOR VERIFIED with Netherlands exit and nonzero counters (113.9 KB down / 72.6 KB up at observation). Tor via WARP was left connected for the user. WARP remains transport only; Tor is the verified final exit. The current engine tracker includes internal Tor relay traffic as well as app TUN traffic in this chained mode; these totals are not unique payload or carrier usage. No Snowflake/obfs4 bridge, forced-country selector or UDP support is claimed. No public release or website changes were made.


Android 1.8.1 native traffic totals: CI run 48959722172 passed the native direction/closed-total/reset/flow tests and rebuilt all four ABIs. The archive and AAR SHA-256 were verified and the artifact pin updated; Android release/unit/lint and instrumentation-APK compilation passed. Physical-device checks required VPN-bound HTTPS plus positive download/upload counts reaching the main process: Auto REALITY/SG passed in 6.309 seconds, Shadowsocks via personal WARP passed in 32.152 seconds (12,460 download / 1,963 upload bytes at sampling), and Japan OpenVPN via WARP passed in 18.471 seconds (34,119 / 14,504 bytes). Fixtures now explicitly disable/restore VLESS mode while checking other native modes. The separate helper was removed. Original Auto REALITY was reconnected afterwards; visible UI showed verified status and 17.7 KB downloaded / 7.6 KB uploaded. Stats polling is non-blocking with respect to engine startup locks. No WARP stats logic was replaced, no profiles were cleared and no public app release was made.

Background gradient refinement (Android 1.8.1 / Windows 1.4.1): replaced the initial edge veil with combined radial/vertical alpha masking. Android uses an isolated drawable layer with DST_IN; Windows uses an image opacity mask and a theme-colored radial veil. The original PNG remains unchanged. Android release build/lint passed and the update was installed in place; handset light/dark portrait screenshots verified smooth fade and readable controls, then the original dark theme was restored. Windows package build and 95 self-checks passed. Preview ZIP/APK were refreshed locally; no release/website changes or VPN connections were performed.

Android 1.8.1 / Windows 1.4.1 background: built-in image_gen produced a transparent 1254×1254 PNG (1,667,418 bytes). Alpha transparency and byte-identical Android/Windows copies were checked; prompt/source notes are in assets/artwork/ARTWORK.md. Android release build/lint and 59 JVM tests passed. Signed update installed in place; phone screenshots verified light/dark portrait and dark landscape readability. Original dark theme and rotation settings were restored; no VPN connection was started. Windows package built and 95 self-checks passed, including UI construction with the embedded decorative resource. Its background ignores input and has no automation peer. The active Windows VPN was left running; the new Windows package was not installed over that running app. Local artifacts: dist/K-VPN-1.8.1.apk and dist/K-VPN-Windows-1.4.1-x64.zip. These preview versions are not published; website/stable releases remain Android 1.8.0 and Windows 1.4.0.

Android 1.8.0 country-row selection fix: reproduced a country-name tap leaving the VLESS picker open on the installed ms build while disconnected. The row tooltip consumed touch handling without forwarding ListView item selection; replaced it with an accessibility description in the shared VLESS/Shadowsocks quality row. The signed update passed the release/unit/lint build and was installed in place. Actual device taps then selected Austria from its country name and Australia from the right-side ms area, each dismissing the picker and updating the main label. Original Romania/OpenVPN selection was restored afterwards; no VPN connection was started. Added and compiled a real-touch ListView regression fixture. Its automated instrumentation run was not performed because installation of the separate test-helper APK was rejected with INSTALL_FAILED_USER_RESTRICTED; this did not block the signed main-app update or the successful direct UI checks.

Windows 1.4.0: Release build has zero warnings/errors. Ninety-six self-checks passed, including actual final ZIP extraction through the updater, strict VLESS/SS parsing, DPAPI proxy storage, native config checks for TUN/proxy/SS-over-personal-WARP and theme-aware picker construction. Isolated native proxy HTTPS tests fetched public keys at runtime and verified Shadowsocks PL and VLESS SG exits plus independent HTTPS access; no system routes were changed by those tests. After the user exited the existing WARP app, computer-use inspection verified the light protocol picker, vector icons, animated sections, circular spinner, countries/flags and progressive TCP samples. The user accepted the public-server notice and UAC for Auto REALITY: the Windows app verified matching proxy/system exits plus HTTPS, and an independent no-proxy system trace reported SG/warp=off with example.com HTTP 200. Existing WARP profiles/settings were retained. Final package includes later picker-fit and exit-flag polish; it is dist/K-VPN-Windows-1.4.0-x64.zip, built from the 1.4.0-final output folder. Current running test app is the earlier 1.4.0 build. Full-system Shadowsocks switching awaits the user accepting its distinct provider notice; SS-over-WARP native schema is checked but that transport is not yet claimed verified full-system. No release, main-branch push or website changes were requested/performed.


Android 1.8.0 VLESS/Shadowsocks TCP quality: 59 JVM tests passed, release build/lint passed with zero errors. Tests cover threshold boundaries, deduplicated probes, cancellation without late callbacks and rejection of private endpoints. Phone inspection confirmed progressive VLESS country samples (including 290 ms in orange and 307 ms in red), signal bars, distinct Not tested states and Shadowsocks TCP unreachable results. The dark-theme screenshot is in ignored work/vless-tcp-ms-device.png. Samples do not authenticate the VPN or measure throughput. VLESS measures up to two candidates per visible country, with four bounded worker threads; list detachment cancels outstanding work. Refresh obtains new samples. No connection was started by this UI verification, and the picker was dismissed after testing. Extended automated scrolling could not consistently obtain Android's UI-idle state during progressive updates, so verification relies on the captured screenshot and observed visible rows rather than a complete all-country scroll pass.

Android 1.8.0 automatic public REALITY countries: 55 JVM tests passed; release build/lint passed with zero lint errors. A physical-device test explicitly required live HTTPS fetching, obtained 37 directory countries and 16 compatible SG candidates in 0.473 seconds, checked encrypted cache reuse and preservation of the private import. UI country selection and public-server consent were exercised. Singapore full-tunnel verification passed in 3.319 seconds and Auto passed in 3.434 seconds; both required a public SG exit and VPN-bound HTTPS 200 from Cloudflare and example.com. Both disconnected afterwards. Auto remains selected and the private import remains separate. The test helper was removed. Some upstream country classifications may have no compatible REALITY TCP keys when selected. No credentials are bundled or logged; no public app release or website links changed.

10 December 2026. Public APK version code 7, version name 1.2.0.

## Update checks

- Signed release build, 13 JVM tests and Android lint passed.
- Update-policy tests cover numeric version comparison, invalid version labels, non-official/insecure download URLs, URL credentials/traversal/ports and complete SHA-256 digest requirements.
- APK metadata was checked independently: com.kvpn.app, code 7, version 1.2.0, min SDK 26.
- v1.2.0 and v1.1.0 have the same release signing certificate, allowing normal profile-preserving updates.
- The update implementation downloads only on user request, verifies metadata/digest/size/package/version/certificate, and uses a read-only single-file content URI for Android's installer.
- Android must approve the per-source install permission and final installation. Interactive installer integration verification follows publication of the stable update feed; it must not be claimed complete from unit checks alone.

## Connected visuals

- A signed update-flow QA build containing the new code was installed with old version metadata solely to exercise the real stable update path. This QA APK stays under ignored work/ and is not a release asset.
- On the physical handset, saved personal profile reconnection returned WARP VERIFIED at 188.114.98.1:500.
- Screenshot confirmed the in-app K badge, power glyph and verified text are green and the outer ring is a complete circle. The status icon provided by Android can retain system-controlled styling.
- Traffic counters increased and the personal profile remained present across signed updates.

## First-connection explanation

The initial setup verifies a temporary WARP route, creates a device-specific identity, then switches to and verifies the personal tunnel. Reconnects reuse the encrypted identity and saved endpoint. The UI now labels setup steps 1/3, 2/3 and 3/3 and includes a Settings explanation. This improves clarity; it does not skip verification or promise a fixed connection time.

---
# K VPN validation record

10 December 2026. Current release: 1.1.0, version code 6.

## Build and artifact checks

- Signed release build passed with Gradle 8.9, Android Gradle Plugin 8.7.3, JDK 17 and compile/target SDK 35.
- Eight JVM tests passed: real UDP relay translation/payload preservation, protected-socket enforcement, endpoint validation, config handling and bounded reads.
- Android lint passed. Release signature and APK ZIP alignment are verified before delivery.
- Four dedicated public setup identities were generated. Their keys are distinct and none matches either pre-existing personal profile under private/.
- Two additional Android instrumentation tests compile. They exercise Keystore-backed default/imported-slot separation and ensure editing a setup route never promotes public setup keys into personal storage. Their test APK installation was rejected by the handset with INSTALL_FAILED_USER_RESTRICTED, so these two tests were not executed; do not count them as passing tests.

## Ready-made first connection: physically verified

Handset: model 2510ERA8BC, Android 17/API 37.

- Version 1.1.0 opened in Built-in Free WARP / ready mode without selecting or importing any new .conf file.
- First-use terms were accepted by the user, followed by Connect.
- Temporary setup traffic was verified through WARP. The app automatically registered a separate device identity over that connection and switched to it.
- Native app log reported Personal WARP profile activated. The UI showed WARP VERIFIED and Built-in Free WARP / personal profile, with nonzero increasing upload/download counters.
- Working endpoint was 188.114.98.1:500 on the target Wi-Fi.
- Setup session logged 94 sent / 61 received UDP packets before switching to the personal tunnel. Connected state was displayed only after the personal tunnel's HTTPS trace confirmed WARP.
- After reinstalling the final signed build over the existing app, the personal-profile indicator was still present without repeating setup or deleting the existing imported profile.
- No user-specific WARP key was embedded in the APK. The only static setup credentials are the four newly generated, intentionally public bootstrap profiles.

## Prior target-Wi-Fi checks

The user clarified that PC and phone Wi-Fi were different. In 1.0.4, expanding fallback to 32 WARP address/port combinations discovered 188.114.98.1:500. Disconnect/reconnect with the saved endpoint succeeded. A short background check retained both native VPN and foreground coordinator services. Long-term battery-saver persistence was not tested.

## Limits

The bootstrap pool is intended for temporary setup and is not a high-concurrency provisioning service. Fresh registration depends on Cloudflare's unofficial API and a reachable setup route. WARP endpoint filtering, revocation, concurrent bootstrap use or upstream rate limits may prevent setup. Retry or optional personal WARP config import remain available.

Personal/imported runtime profiles and release signing material are excluded from the source ZIP and APK. Dedicated public setup assets are intentionally included. Imported configs remain WARP WireGuard configs; arbitrary other VPN providers, MASQUE and Amnezia are not supported.

## Completed handset update integration — 1.2.0

- An update-flow QA installation with old metadata (code 6 / name 1.1.0), signed by the normal release key, checked the live stable release feed and offered v1.2.0.
- The user selected Download & install. The app downloaded and validated the public release APK.
- Activity logs confirmed Android's per-source installation settings were opened by K VPN, then ACTION_INSTALL_PACKAGE was launched by K VPN with content://com.kvpn.app.updates/ and a temporary read grant.
- The user approved Android's installer. PackageManager then reported code 7 / name 1.2.0 installed by the system package installer, rather than an ADB replacement.
- The personal profile was still present after the update; no new .conf import was requested.
- This completes the real in-app download-to-installer update test. The temporary QA build is not distributed; the public release asset is code 7 / version 1.2.0.


## 1.2.1 connected ring adjustment

Both outer circles are now drawn only while disconnected or connecting. The green center button remains visible when connected. Release build, Android lint and all 13 JVM tests passed. Physical-device visual verification has not been repeated for this release.


## 1.3.0 exit IP country

Release build, Android lint and 15 JVM tests passed, including country flag formatting and invalid country rejection. The country request is bound to an Android VPN Network, uses HTTPS, is time limited and cannot delay the connected state. Generation guards discard stale results after disconnect or reconnect; disconnected UI hides location. No current handset visual/network check: USB device absent.


## 1.3.1 compact dashboard

Release build and Android lint passed. The fixed 264 dp power area is replaced with remaining-height allocation, with a 136 dp minimum. Heading, gaps and cards are compact; scroll remains available for large text and short windows. Update installed successfully on the connected handset. Visual fit verification is pending phone unlock.


## 1.4.0 automatic profile recovery

Release build, Android lint and 22 JVM tests passed. Seven recovery tests cover verified replacement ordering, blocked setup network (no registration), failed replacement (old identity retained, one registration), cooldown, registration failure, cancellation during registration and cancellation before networking. Recovery is limited to saved built-in profiles; imported profiles are excluded at both entry points. Recovery uses temporary setup tunnels and never saves their keys as personal profiles. First-use identities now also wait for verification before storage. APK installed on handset; real failed-profile recovery has not been exercised on the handset (locked).


### Physical handset recovery verification (2026-12-10)

A temporary signed QA build simulated failure of the first eight saved-profile verifications in memory, leaving stored profile data untouched. The production recovery path then used real WARP setup tunnels, real registration and real replacement-tunnel HTTPS verification. At handset log time 16:16:37.423, KVPN recorded `Personal profile recovery verified and saved`. A screenshot captured WARP VERIFIED, the saved endpoint 188.114.98.1:500, country/flag/public IP, and increasing transfer counters, with the entire dashboard visible without scrolling. The initial attempt was canceled; the second completed successfully. This validates recovery after simulated failure, not natural provider revocation.

The QA APK was replaced with the unchanged public v1.4.0 release APK using install -r (Success), retaining the recovered profile. Release SHA-256: e6f4129a5021b6ca347997deeedd70a17ffb91014c3e6cca2abd6b5dbaa2a3d5. No QA code is committed or published. A normal reconnect after restoring the production APK still requires the user's Connect tap.


## 1.5.0 light/dark appearance

Release build, Android lint and all 22 existing JVM tests passed. Light navigation-bar theme resources are qualified for API 27+, retaining API 26 support. Default preference is light, and theme recreation preserves the application-scoped VPN controller. Signed update installed on the handset. Handset visual verification of both themes awaits unlock.


## 1.5.1 button-edge loading ring

Release build and Android lint passed. Removed both outside circles; loading now draws a rotating blue gradient at the same radius as the button border, with a 3 dp stroke. Idle/connected retain their normal border; connected green and both themes remain supported. Signed update installed successfully. Handset is locked, so visual verification has not been repeated.


## 1.5.2 connection state colors

Release build, Android lint, APK signature and alignment checks passed. Handset screenshots verify light-theme red idle and blue connecting states, with a rotating full blue gradient on the button edge and no outside circles. The dashboard fits without scrolling. Live connection verification passed: after initial handshake failures on other endpoints, endpoint 188.114.99.1:500 connected and WARP VERIFIED appeared with green button/badge/status. Screenshot showed country/flag/IP, connection duration, and 35.5 KB downloaded / 22.8 KB uploaded. The rotating gradient changed position between loading screenshots. Red idle, blue loading and green connected screenshots were captured on the handset.


## 1.5.3 stable circular button

Release build, Android lint and 24 JVM tests passed. Geometry tests cover the 92 dp radius cap at different display densities, narrow widths, center/edge hits, outside hits and bounding-box corner rejection. Android touch handling rejects outside ACTION_DOWN and cancels pointer moves/releases outside the same visible circle. Native performClick remains available for keyboard and accessibility. Country/IP space is reserved while disconnected; headline/subtitle/time labels retain consistent minimum heights. Signed update installed on handset; the user confirmed that the corrected button interaction works.


## 1.5.4 raised button surface

Release build and Android lint passed. Signed update installed on handset, and a screenshot verified dark-theme idle surface shading, upper highlight and soft shadow. Fixed circle geometry and hit-testing remain unchanged from 1.5.3, whose interaction the user confirmed works. Surface gradients are cached between animation frames and invalidated on state/theme/size changes. Live connection verification was not repeated for this visual-only change.


## Windows 1.0.0

.NET 10 WPF build passed with zero warnings/errors. Nineteen self-checks passed for all four setup identities and both proxy/TUN config schemas against pinned sing-box 1.14.8, malformed-profile rejection, DPAPI round trip, non-plaintext storage, setup engine startup and owned-process cleanup. Configuration is piped through stdin and the engine SHA-256 is checked.

Physical Windows test passed: setup WARP verified on 188.114.99.1:500; a unique per-PC identity was registered, DPAPI-encrypted and then verified through the full-system TUN. The user manually accepted UAC. KVPN adapter appeared Up (sing-tun Tunnel). A no-proxy HTTPS Cloudflare trace returned warp=on, colo=BKK, loc=MM. A no-proxy DNS/HTTPS request to example.com returned HTTP 200. The app showed WARP VERIFIED, green 3D power button, country/IP and duration. The PC's Throne system proxy was disabled by the user for this check.

An initial registration HTTP 400 was fixed by buffering the JSON request with a known content length. Pending identities are encrypted separately and promoted only after full-tunnel verification, so temporary TUN failures do not cause repeated registrations. Recovery cooldown applies to replacement of an existing personal identity. Test-only provisioning command was removed from the final application. Process cleanup was exercised in self-checks; manual full-system Disconnect/route-restoration verification is still pending the user's click.

Windows release is separate (windows-v1.0.0), explicitly not GitHub Latest, to preserve Android in-app update discovery. Windows uses a portable, self-contained x64 ZIP; a commercial Authenticode signature is not present.


### Windows full-system shutdown observation

After the user closed Windows 1.0.0, no K VPN process or KVPN adapter remained and a direct no-proxy trace returned warp=off. This completes the previous pending app-exit/route restoration check.

## Windows 1.0.1 compact icons

.NET build/publish passed with zero warnings/errors. Physical desktop visual checks confirmed the embedded K icon in the native title bar, crisp moon/sun/settings vectors, no persistent white button tiles, light/dark theme switching and Settings menu opening. Accessibility exposes only named theme/settings buttons without separate glyph text nodes. Tooltips and names change to the target theme. Restored Light after testing and left the updated app open. VPN engine/profile code is unchanged; a new VPN registration/connection test was not needed for the icon-only change.


## Windows 1.1.0 updater

Build passed with zero warnings/errors. Forty-eight self-checks passed, including stable Windows channel selection, Android/draft/prerelease exclusion, digest requirements, numeric version comparisons, hostile URLs, path traversal/unexpected files, simulated locked-file rollback, preserving unmanaged files, successful replacement, and unpacking an actual published-layout Windows ZIP with product/version checks. Engine/config/DPAPI/process cleanup checks continue to pass. A real UI download/helper/restart test against the public release is pending publication.

The hidden helper re-fetches official release metadata and verifies the archive independently of the local plan. It checks the parent process path/start time/hash and its own copied executable hash, waits for a ready/approval handshake and the parent process to exit, and only replaces whitelisted application files. Personal/imported profiles and settings are not part of the update package. No shell scripts or command strings are used for installation.


### Windows 1.1.0 real update result

The user activated Download & install after the update offer was prepared. The helper cache records `Updated to 1.1.0`, with ready and apply-approved handshakes present. The replaced bootstrap EXE SHA-256 exactly matches the public 1.1.0 executable. Theme, profile selection and terms preferences are preserved. The personal encrypted profile remains present; its encrypted bytes changed during the intervening use/reconnect, so byte-for-byte profile preservation is not asserted. Update code only replaces the whitelisted application files outside the profile directory.

## Windows 1.1.1 system tray

Build/publish passed with zero warnings/errors; all 48 existing checks passed including package validation. Close now cancels window closure and hides it without disposing the controller/engine. Explicit Exit, updater handoff and UAC restart request real shutdown; session ending allows normal shutdown and idempotent cleanup. NotifyIcon owns and disposes its K icon and native menu. Hidden windows keep connection monitoring and stop loading animation. Physical tray interaction checks are waiting for the user to dismiss a Windows Firewall permission dialog; no security prompt was automated.


## Windows 1.2.0 — country mode

11 December 2026. Build succeeds with zero warnings/errors. 62 offline/live-directory schema checks passed, including existing WARP, DPAPI and updater checks; CSV quoting, invalid country codes, script/plugin/duplicate directive rejection, local endpoint rejection, encryption restrictions, IPv6 blocking and no direct final route. Three current VPN Gate configurations passed the pinned sing-box 1.14.8 validator. Live directory parsing returned 96 compatible servers in the saved snapshot (availability changes).

Live proxy connection was attempted without modifying system routes. Windows rejected the engine's outbound socket with access-permissions error 10013. No verified Free VPN connection or full-system country-mode connection is claimed. Computer Use could not initialize: "failed to write kernel assets ... path ... (os error 3)" twice, so native visual/interaction verification remains pending. No firewall/security settings were changed. The application now reports the access-denied case and does not show Connected. A user-approved Windows full-tunnel test is still required.


## Windows 1.2.1 — Free VPN connection fixes

11 December 2026. 64 checks passed, including regression checks excluding username/password from certificate-only VPN Gate endpoints and disabling route auto-detection for non-TUN proxy tests. Full-system TUN configuration retains auto-detection to prevent routing loops and uses the existing administrator launch.

A real Japan VPN Gate tunnel established in roughly 3 seconds after correcting authentication. An HTTPS Cloudflare trace fetched through the tunnel returned loc=JP. The previous socket access-denied error was reproduced with interface binding in the non-elevated proxy probe; disabling unnecessary binding for that non-TUN probe removed the error. The existing sing-box blocking firewall rules reference an old test path and are inbound rules; no firewall/security rules were modified. A full-system user-launched connection test remains separate from this verified proxy test.

A subsequent request to the same Japan volunteer server returned authentication-failed, illustrating variable volunteer availability. One successful tunnel/JP HTTPS trace is verified; continuous availability is not claimed. Terminal authentication errors now advance promptly to the next same-country candidate.


## Windows Japan full-system connection verification

11 December 2026, after the user selected Japan, clicked Connect and accepted UAC: KVPN adapter was Up with an IPv4 default route via 172.29.91.2, metric 0. An explicitly no-proxy HTTPS Cloudflare trace returned loc=JP and warp=off; independent no-proxy ipwho.is lookup returned success=true, country=Japan, country_code=JP. HTTPS example.com returned 200. This verifies Windows system traffic through Japan community VPN, separately from earlier proxy-only tests. No security/firewall settings were modified. The minimal connection-status.json was absent and elevated process executable metadata was inaccessible; running version and visual Connected state were not independently verified.


## Android 1.6.0 — Free VPN country mode (physical-device verification pending)

11 December 2026. Native engine built successfully for arm64-v8a, armeabi-v7a, x86 and x86_64 using sing-box 1.14.8, Go 1.26.0 and gomobile 0.1.12. Stripped engine provenance is recorded in android-engine/artifact.properties; resolved dependencies are in go.sum. The AAR SHA-256 matched its CI checksum. Engine source/build workflow are included; the binary remains an ignored local dependency under app/libs/.

31 JVM tests passed (zero failures/errors), including seven new CSV/directory/OpenVPN security/routing tests. A live saved directory yielded 96 compatible profiles and Android-generated configuration passed the pinned desktop engine schema checker. Release lint passed with no errors; seven existing PowerView allocation/accessibility warnings remain. Native invalid-config instrumentation test and release test APK compile successfully but were not run because ADB listed no connected device.

Final signed APK: com.kvpn.app, code 17, version 1.6.0, min SDK 26, target SDK 35, all four ABIs. Size 67,089,722 bytes, below the existing updater 100 MiB limit. Native libraries are compressed and extracted by Android to keep downloads compatible with existing clients. APK signature matches Android v1.5.4's certificate. ZIP alignment passed; new 64-bit engine ELF LOAD segments align to at least 16 KiB, 32-bit to at least 4 KiB. Final SHA-256 is in dist/SHA256SUMS-Android-1.6.0.txt.

No physical Android JNI/runtime connection, VPN permission flow, country UI or WARP-to-Free-VPN switching is claimed verified. The earlier real Japan connection evidence applies to Windows only. The Android build remains unreleased pending device testing; public download links were not changed.


## Android 1.6.5 — verified physical-device connections and switching

11 December 2026. A physical Android 17 arm64 handset was updated without clearing app data. Initial tests identified a blocked directory API, missing native interface initialization, and a native crash when the sing-box and original WireGuard Go runtimes shared one process. Fixes add validated dated directory caching, startup interface discovery and native-engine process isolation. A signature-protected internal channel carries status/control metadata only; private profile keys remain in the app's encrypted store and are loaded by the VPN process under the same application UID.

On the current Wi-Fi, five direct Japan OpenVPN candidates did not verify. A consented personal WARP transport then carried Japan OpenVPN successfully. A targeted device test independently required Cloudflare trace loc=JP and HTTPS example.com status 200. WARP independently required warp=on/plus and HTTPS status 200; the first WARP test exercised successful built-in profile recovery.

The isolated-engine test completed Japan → WARP → Japan in one main-process lifetime with no crash (208.234 s). Each Japan leg asserted Japan egress and HTTPS 200; the WARP leg asserted WARP service and HTTPS 200. WARP needed alternative route attempts on this network before succeeding and saved its working route. This test used the same functional code as the final build with local diagnostic logging enabled. Final APK disables diagnostic logging.

Final build: 36 JVM tests passed; release lint has zero errors (existing PowerView warnings remain). The native platform interface regression test passed in CI. The final APK was installed, and a physical-device metadata check passed for signature-only IPC permission, denied shell access to that permission, a non-exported VPN service, BIND_VPN_SERVICE protection and a separate :free process. Both ARM and x86 ABIs are included; all 64-bit native ELF LOAD alignments are >=16 KiB, 32-bit >=4 KiB. APK ZIP alignment and the existing v1.5.4 signing certificate match were verified. SHA-256 sums accompany the final APK and source archive. Temporary diagnostic files and the test helper package were removed from the handset. The app is left disconnected after testing.

No mobile-data test was performed. Direct community connectivity remains network/provider dependent; this Wi-Fi uses WARP transport for Free VPN. No system security/battery settings were changed by the agent. The user changed the display sleep interval for testing. Android release publication and website Android links remain unchanged pending a release request.


Android 1.7.0: 42 unit tests passed, including measured TCP ranking, no-measurement fallback, cancellation, manual-country boundaries and backup-country selection. Release lint has zero errors. A physical-device Auto Free VPN test passed in 124 seconds after retrying community candidates; it required VPN-bound public-IP trace and independent HTTPS 200. The test restored prior mode/country/Auto preferences and disconnected afterward. Picker results show direct TCP samples with a local check time; they do not claim throughput or guarantee VPN handshakes. Sampling is bounded to at most two candidates in each of 20 countries (five candidates for a manual-country connection), six concurrent sockets and an eight-second scan deadline.


Windows 1.3.0: Release build and 68 built-in checks passed, including eight new quality-ranking/fallback/manual-country/cancellation checks. Network dialog XAML parsed successfully. A production-directory/quality probe on the local PC returned measured country response times and selected the lowest sampled TCP response as the first Auto candidate. This check did not start a system VPN or perform an update installation.


Android 1.7.1 / Windows 1.3.1: Release builds passed. Windows self-test has 68 checks and the updated three-row picker XAML parsed successfully. On the Android handset, a single tap on Auto and then on Japan each saved the selection and dismissed the chooser without starting a VPN. The original WARP selection was restored after these checks; no profile was removed.


Android 1.7.3: Full-screen network picker was inspected on the handset in portrait and landscape. Section headings were absent; the landscape grid displayed all ten available countries plus Auto in three columns. Rotation kept the picker open and rebuilt the layout. The original portrait rotation-lock setting was restored. Release build/unit checks passed; Windows was not changed.


Android 1.7.4: Release build/unit tests passed. A signed device UI test rendered the three pill-switch states in both themes, verified switch checked semantics and rejection of an outside touch, and passed in 0.297 seconds. The rendered Connected state was a standalone view fixture, not an active VPN claim; no VPN connection was started by this design test.


Android 1.8.0 development: 47 JVM unit tests passed; release build and lint passed with zero lint errors. All three public VPNBook servers passed isolated PC proxy HTTPS checks. Direct provider-page access timed out on the handset; a verified WARP bootstrap fetched three keys and the encrypted-cache test passed. After user approval of provider terms, direct Shadowsocks attempts on the current Wi-Fi did not verify. The WARP-transport Shadowsocks device test passed in 25.043 seconds, then the final build passed again in 23.419 seconds, requiring a public provider exit in PL/CA and VPN-bound HTTPS 200. A provider refresh request while connected also returned three validated keys. Background live refresh is best-effort; the refresh API can fall back to encrypted cached keys. Provider keys are not bundled in source/APK or printed in diagnostics. The signed APK was updated in place without clearing app data. Tests disconnected the VPN afterwards; the test helper was removed. Windows and public release links were not changed.
Android 1.8.0 network picker: WARP, Shadowsocks and OpenVPN start collapsed on each opening. Physical-device accessibility checks verified all three Show controls expand to Hide; OpenVPN loading is deferred until expansion. Release build, unit checks and lint passed. Updated APK installed in place.
Android 1.8.0 inline picker refinement: handset inspection confirmed Shadowsocks expands within Choose network, displaying Auto plus three cached PL/CA servers while WARP and OpenVPN headers remain visible. WARP has a cloud icon; section labels use separate right-aligned action and chevron views. Release build/unit checks/lint passed and the APK was updated in place.
Android 1.8.0 section icons/animation: added theme-tinted cloud, paper-plane and lock vector icons for WARP, Shadowsocks and OpenVPN. Section expansion/collapse uses AutoTransition and rotating chevrons, respecting disabled Android animators. Build/unit/lint passed. In-place installation and physical-device expand/collapse checks for Shadowsocks and OpenVPN passed; intermediate animation frames were not recorded.

Android 1.8.0 VLESS + REALITY import: 51 JVM tests passed; final signed release build and lint passed (zero lint errors). Device import encryption/round-trip passed in 0.092 seconds on the final APK, restoring any original VLESS file afterwards. The picker and masked import dialog were inspected on the handset. The old engine correctly failed the native smoke test because uTLS was absent. CI run 48950675165 rebuilt all Android ABIs with with_utls; archive and AAR SHA-256 were verified, and the artifact pin was updated. On the final APK, VlessNativeDeviceTest passed in the isolated :free process in 0.165 seconds with a REALITY/Vision outbound, no TUN inbound and no server connection. Build that test APK using :app:assembleReleaseAndroidTest -PkvpnNativeTest; normal tests retain the main process by default. The test helper was removed. No actual VLESS internet connection is claimed because the user has no access key yet. WARP/Shadowsocks/OpenVPN profiles and selections were kept; no public app release or website links were changed. The engine-only CI build branch is codex/android-reality-engine.
Android 1.8.0 public VLESS connection: the user requested a free-key test. Public keys were fetched from Au1rxx/free-vpn-subscriptions; 12 of 18 compatible candidates verified HTTPS in isolated PC probes. A Singapore candidate was imported through the normal masked Android UI and the imported-server notice was accepted through the app flow under that test authorization. The final physical-device test started the connection normally, required the app-owned VPN network, verified a public IP/SG exit and HTTPS 200 from both Cloudflare trace and example.com, and passed in 2.415 seconds. It disconnected afterwards. The public key remains encrypted as the selected VLESS import; existing WARP/Shadowsocks/OpenVPN profiles were kept. No key was bundled, printed or committed; no privacy/availability guarantee is made for this third-party public server. The first verification harness was corrected to start the VPN after instrumentation restarts app processes. Test helper removed.


## Android 1.12.4 connected network selection — Redmi verification

Signed in-place update from 1.12.3 (52) to 1.12.4 (53) installed on the connected Redmi. The physical-device instrumentation test passed: DNS-over-HTTPS verified; opening/cancelling the chooser preserved the connected session; selecting WARP from connected DNS waited for native teardown, removed the old VPN interface, persisted WARP and remained idle; WARP then verified via HTTPS (port 500, about 38 seconds on this network); selecting DNS from connected WARP again removed the interface and stayed idle with DNS selected. The saved personal profile identity remained unchanged. The test finally selected WARP and left it disconnected. The temporary test package was removed; the main app and its data remain installed. Test startup requires manually opening the app on this HyperOS device because background activity launch is blocked. The fixture waits for both native IDLE and the deferred UI preference commit.


## Auto mode local builds: Android 1.13.0 / Windows 1.9.0

See AUTO-MODE.md. Android 102 JVM tests passed, signed APK/lint completed, and Redmi Auto WARP and controlled-unreachable-WARP → verified REALITY tests passed after real user notice acceptance. The forced-failure fixture restored the exact personal profile and automatic-endpoint setting in finally. The phone was left with Auto selected, disconnected. Windows 177 self-checks passed against the final 1.9.0 ZIP; live Windows Auto and the unavailable blocked ISP were not tested.

## Managed OpenVPN UDP local validation

- VPS Python tests: 32 control/store/integration tests passed, including authenticated admin key creation, second-device rejection, private session issuance, heartbeat, reset revocation, anonymous rejection, lease expiry and idempotent counters.
- Redmi: ManagedUdpDeviceTest passed with owner-approved managed notice, HTTPS bound to the owned VPN, heartbeat for more than 30 seconds, positive VPS usage and unchanged original WARP profile. Test ended disconnected.
- Windows isolated native engine: expected VPS exit and HTTPS plus heartbeat and usage passed. Dedicated test licence only: disable, immediate expiry and exhausted allowance each cut live traffic and refused renewal. Production family licence settings were not changed. The first isolated connection probe failed; a retry and subsequent policy rounds passed. This is not a long-term reliability claim.
- Manager 1.8.0 build/lint passed. Fingerprint login and visual review of the new tab remain owner-driven. No new release was published for this local change.

## Android 1.15.1 first-setup rotation

- 115 JVM tests passed. New coordinator tests cover identity/port rotation, different setup versus personal routes, manual endpoint retention, cancellation before/during probes and registration, unverified-profile rejection, bounded registration retries and search budgets.
- Signed release build and lint passed, retaining the existing signer. The connected Redmi was updated in place to 1.15.1 (code 57).
- WarpFirstSetupDeviceTest passed with isolated Android Keystore-backed storage and native localhost proxies on the phone's physical network. A controlled first-candidate failure triggered profile rotation, then real WARP setup verification, registration and new-personal WARP verification/commit completed in 4430 ms. Original personal/imported profile contents were unchanged and disposable storage was removed.
- This test exercised the production coordinator with proxy-based native probes, not a full-system fresh-install TUN or the unavailable new phone/other ISP. No universal ISP compatibility or timing guarantee is claimed. Existing personal-profile connection flow is retained.

## Windows 1.11.1 first-setup rotation

- Build/publish passed; 219 self-checks passed including new identity/port rotation, separate personal routes, pending resume without re-registration, cancellation, budget/failure behavior and access-denied propagation.
- The explicit live proxy coordinator check passed in 5620 ms: controlled unavailable initial candidate → another public setup identity → actual registration → actual new-personal WARP/HTTPS verification → workspace DPAPI round trip.
- Existing personal/imported/pending, settings and VIP secret file hashes were unchanged during the live test. No system TUN was created; the existing user's running VPN was not stopped. Test credentials stayed in workspace encrypted files and were removed after verification. The release ZIP contains only the eight expected application/license entries.
- Full-system fresh-install Windows TUN and another ISP were not live-tested. Windows 1.11.1 is the release containing these changes.

## Windows 1.11.2 connection screen

- 237 self-checks cover session baseline/deltas, repeated samples, reset/recreated adapters, inactive-to-active baseline, exclusion of unrelated adapters, units/status text, deferred/one-shot error notices, retry/cancel and private-address redaction.
- Eight light/dark idle/connecting/connected/error previews rendered and passed compact layout bounds. Native viewport remains 360×560 including the window frame; Download/Upload cards remain below the network selector.
- Existing KVPN adapter was present with zero counters but no active full-system session. Actual byte movement across every transport was not live-tested. Samples are Windows virtual-adapter traffic totals, not a speed test or server billing allowance. These UI changes are included in Windows 1.11.2.


Android 1.15.2 connection UI: 123 JVM tests and release lint/build passed. In-place signed APK installed on Redmi 2510ERA8BC. ConnectionUiDeviceTest passed 16 portrait/landscape, light/dark, idle/connecting/connected and error-dialog previews. Screenshots are in work/android-connection-ui-previews. Existing profile and selected settings matched before/after; no VPN/controller state was changed. The original process crash came from a test assertion thrown on the UI thread: private IPv4 redaction missed an IP followed by sentence-ending punctuation. Added that regression case, corrected the boundary and moved test failure propagation to the instrumentation thread. Final rerun passed. No new live tunnel/speed measurement is claimed.

Choose Network VIP-style follow-up: signed release build/lint and JVM tests passed. Redmi presentation suite passed 20 state/dialog/picker previews, including collapsed full-screen network picker in both orientations and themes. Profile and selected settings retained. Picker screenshots visually inspected; live directory fetch and network connection were not exercised by this presentation test.

Network chevron alignment follow-up: replace font glyph arrows with centered 24dp vector drawables in equal 28dp slots, 2dp stroke. Release build/lint/JVM tests passed and main APK installed in place. Latest instrumentation rerun was blocked by INSTALL_FAILED_USER_RESTRICTED for the helper APK; no new on-device screenshot pass is claimed for this final icon adjustment.

Single-container picker follow-up: release build, lint and JVM tests passed; main APK installed in place on Redmi. Expanded sections now own their weighted body; inner list surfaces are transparent and country rows have no border. This final layout adjustment has not been verified by a new physical screenshot/instrumentation run.

Bottom navigation follow-up: Home, Networks, VIP and Settings share fixed bottom navigation on Home and full-screen pickers. Redmi presentation suite passed 20 light/dark portrait/landscape state/dialog/picker previews with profile/settings retained. Main and picker navigation layouts visually inspected. Final selected-tab highlight was rounded to match the glass surface; live VPN state was not altered by tests.

Landscape card/navigation spacing: 20 Redmi portrait/landscape light/dark state/dialog/picker previews passed. Landscape card corners reduced to 12dp; traffic cards use 16dp horizontal and 8dp vertical padding with 58dp height. Navigation captions have explicit centered bounds and no font padding. Screenshots reviewed; removed extra font padding from network title/route to preserve inner space. Profile/settings retained.

Header update notification follow-up: release lint/build/JVM tests passed. Redmi UI suite passed 24 theme/orientation/state/dialog/picker/notification previews with existing profile/settings retained. A temporary in-memory newer-release fixture exercised notification visibility without downloading/installing or writing update settings. Status background and version footer removed. Notification screenshot reviewed. Manual Settings check remains available; saved available-version hint survives recreation and is rechecked before download when release metadata is absent.

Stable connect-button follow-up: release build/lint/JVM tests passed. Redmi 24-preview UI suite passed with a new exact global-rectangle equality assertion for the PowerView across Idle, Connecting and Connected, for each orientation/theme. Setup text, duration/profile slots and network-selector height remain reserved independently of text visibility. Profile/settings unchanged; no live VPN transition was induced.

Stable bottom-group follow-up: signed release build/lint/JVM tests passed; installed on Redmi. 24 UI previews passed with exact global-bound equality assertions for the network label, Download and Upload fields as well as PowerView across Idle/Connecting/Connected, for each orientation/theme. Portrait uses a fixed 190dp network/traffic/profile group; landscape anchors its details at the bottom and reserves text slots. Existing profile/settings retained; no actual tunnel transition induced.

Stable status follow-up: release build/lint/JVM tests passed; updated main APK installed on Redmi. Status now uses full-width fixed-height single-line bounds (40dp portrait, 28dp landscape), centered with no font padding. Extended device assertion to include status bounds across states; rerun blocked because Android rejected installation of the instrumentation helper with INSTALL_FAILED_USER_RESTRICTED. No new physical screenshot pass claimed for this final status adjustment.

Settings page follow-up: release build/lint/JVM tests passed and main APK installed in place. Redmi presentation suite passed 28 theme/orientation/state/dialog/picker/update/settings previews, including opening the in-activity Settings content and returning Home without profile/settings changes. Portrait Settings screenshot visually reviewed. Existing setting actions remain wired to profile, route, updater, Shadowsocks refresh, speed test and help handlers. Page identity is saved/restored and retained on orientation change. No live VPN transition or download/install action was induced.

Matching dialogs follow-up: signed release build/lint/JVM tests passed and APK installed in place. Redmi suite passed 32 light/dark portrait/landscape state/dialog/picker/update/settings/speed-test previews. Speed-test previews verified the dialog is visible and not running; no bandwidth test was started. Speed and message screenshots reviewed. Dialog surface/button styling now shares the restrained page palette through PageSurface; engine, routing and stored profiles/settings unchanged.

Android 1.15.3 navigation transition: release build/lint and 123 JVM tests passed; APK installed in place on Redmi. The 32-preview device suite passed in both orientations/themes, with added Home→Settings→Home navigation, duplicate request suppression while transitioning, completed-transition and explicit cancellation assertions. Existing profile/settings unchanged. System animation opt-out is respected through ValueAnimator.areAnimatorsEnabled; no system animation setting was changed for testing. Full-screen picker default window animations are disabled to avoid overlapping effects. No live VPN transition was induced.

Direct navigation regression fix: release lint/build/JVM tests and Redmi 32-preview suite passed. Added Settings→Networks→VIP→Settings→Home sequences in each orientation/theme, assertions that the original Home PowerView is not rebuilt during non-Home navigation, previous picker windows are dismissed and transitions complete. Source picker dismissal is deferred until destination pre-draw (with cancellation fallback), preventing intermediate Home exposure. Profile/settings retained. No VPN was started.

Single-window navigation redesign after user demonstration: reviewed the user-driven 29-second recording and the new automated transition recording. Networks/VIP now use InlinePage lifecycle adapters that place content in the same Activity window as Home/Settings, without attaching a Dialog window. Replaced snapshot crossfade with 70ms-out/140ms-in content fade-through; page background and navigation stay visible. Final release lint/build and 123 JVM tests passed; Redmi 32-preview suite passed twice, including direct Settings→Networks→VIP→Settings→Home, same-Window identity assertions, no intermediate Home rebuild, old-page lifecycle cleanup and unchanged profile/settings. The 16.4–18.4s recording window shows Settings→Networks→VIP without a Home page in that sequence. No live VPN or bandwidth test was induced.

Stable navigation geometry: release build/lint and 123 JVM tests passed; updated v1.15.3 installed on Redmi. After the user allowed the helper retry, the 32-preview device suite passed. Added exact global-rectangle comparisons for the navigation bar, each of four tab cells and all icon/caption children across Settings→Networks→VIP→Settings→Home, in portrait/landscape and light/dark. Common 12dp side/4dp bottom safe-area padding and constant caption typography now yield matching bounds. System layout flags are consistent from initial Home creation. Profile/settings unchanged. Test helper removed afterward.

Navigation motion follow-up: release lint/build and 123 JVM tests passed; final APK installed on Redmi. The 32-preview suite passed with direct destination navigation, stable navigation-bar/tab/icon/caption global-rectangle checks and retained profile/settings. Content uses 80ms fade-out with 4dp upward motion followed by 200ms fade-in from 8dp below; background/navigation are excluded. Cancellation restores both alpha and translation. System animation opt-out remains unchanged. Test helper removed.

Horizontal slide follow-up: signed release build/lint and 123 JVM tests passed. Updated APK installed on Redmi; 32-preview orientation/theme suite passed with direct Home/Networks/VIP/Settings transitions and unchanged navigation bar/tab/icon/caption bounds. Transition direction follows tab order; outgoing content moves 20dp and incoming content 40dp horizontally while fading. Header page shortcuts, page Back buttons and system Back from non-Home pages use the same navigator. Alpha/translation reset and system animation opt-out retained. Profiles/settings unchanged; helper removed.

Moving navigation selection pill: release lint/build and 123 JVM tests passed; APK installed on Redmi. NavigationBarView draws one interpolated rounded indicator behind static tab cells. A shared normalized position and 220ms deadline continue movement through Activity page replacement. The 32-preview device suite passed, including intermediate-position assertions (not an instant jump), target-position checks, bounds equality for bar/tabs/icons/captions, direct destination sequences and unchanged profiles/settings. Landscape indicator screenshot reviewed. Pause/rotation resynchronize selection; disabled animations snap immediately. Test helper removed.
