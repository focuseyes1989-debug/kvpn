# Android WARP route selection (1.9.4)

Since Android 1.13.0, automatic routing starts with the exact last verified endpoint,
then port 500 on that host and other priority hosts. Ports 4500, 2408 and 1701 appear
early, before trying the remaining port-500 hosts, so a blocked port family does
not consume the entire fast-search window. Manual endpoint selection remains exact.
See [Auto mode](AUTO-MODE.md) for optional WARP → REALITY connection-time fallback.

Each discovery route keeps the existing 1.5-second Android route-settle delay.
HTTPS verification then shares a four-second elapsed-time budget across network
readiness and up to two requests. Each request has at most 2.5-second connect/read
timeouts, plus a scheduled disconnect at the remaining deadline. Cancellation
also closes the active probe. A working VPN interface alone is never success:
the certificate-validated Cloudflare trace must report `warp=on` or `warp=plus`.

Discovery stops launching new routes after 60 seconds. A patient retry of up to
three priority routes allows eight-second verification budgets, within an
80-second search window. These are discovery limits, not a promise that profile
registration, engine shutdown or recovery finish within 80 seconds. Existing
profile recovery happens after route discovery, rather than interrupting it
after eight failures. First-time device provisioning and recovery verification
use the patient budget. Only a verified profile/endpoint is saved; imported
profiles and their selection retain the existing behavior.

No UDP-only socket connect or ICMP ping is treated as evidence of a working WARP
route. Routes remain sequential because only one device VPN owns the TUN.
No background pings or persistent keepalive changes were added.

## Validation on the connected Android phone, 2026-12-13

- Existing build: still connecting after 39 seconds; only three routes visited.
- New build: a verified saved port-500 route connected in 2,091 ms, then 5,520 ms
  on a reconnect. These native-controller measurements exclude UI startup and
  state-publication latency. Network conditions can change between attempts.
- Forced failure: temporarily saved TEST-NET `192.0.2.1:500` through the app's
  endpoint settings with automatic routing enabled. The failed attempt ended
  after 5,891 ms; the next `188.114.98.1:500` route verified successfully, with
  total discovery time 8,029 ms. Success saved the verified endpoint, replacing
  the temporary test endpoint. No keys, imports or profiles were cleared.
- 80 JVM tests passed, including manual endpoint preservation, port ordering,
  valid/deduplicated candidates, invalid inputs and deadline clamping.
- Final signed 1.9.4 (versionCode 40) update installed successfully with existing
  profiles/settings. Saved `188.114.98.1:500` verified in 2,235 ms; the foreground
  UI showed WARP VERIFIED at the first 5.3-second observation. Release lint and
  APK build passed. The phone was left connected through the verified route.

These are measurements on one Wi-Fi connection, not guaranteed connection times
or a test of every fallback, new-device provisioning or profile recovery.

## First install and route rotation (Android 1.17.10)

Automatic setup rotates the four bundled identities across three different UDP 500 hosts, then tries 1701, 2408 and 4500. After up to eight candidates, another sweep shifts the identity per host and extends the attempt limit from 4 to 8 seconds, subject to remaining time. A manual Android endpoint stays fixed while identities rotate. Android history reports numeric setup diagnostics without keys or IP addresses.

Only a verified WARP setup tunnel can carry registration. Once registration succeeds, the public tunnel stops and the new personal identity receives its own route search, including a different port from the setup route when needed. Public setup profiles are never committed as personal profiles. Existing personal/imported slots take the prior path and are not replaced by first setup.

Standalone first setup has a 120-second budget; Auto keeps its 40-second first-setup WARP budget before its existing consented REALITY fallback. Registration has a remaining-budget cancellation/deadline guard. These are bounded search targets, with native tunnel startup/teardown still dependent on Android/network scheduling. No extra background recovery job is added.
