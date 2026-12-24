# Windows Tor transport (1.8.6)

Windows uses the native sing-box relay path for both direct Tor and Tor via WARP;
it does not use Android's Java relay copier. No Java half-close or worker-cap patch
is applied to the Windows engine.

For Tor via WARP, verify an existing personal WARP profile against a bounded set
of routes before starting Tor. Prefer the saved host on UDP 500, then alternative
port-500 hosts, retaining the saved endpoint as a fallback. Each attempt shares a
7-second startup/HTTPS verification budget, within a 30-second total deadline.
Only a verified candidate is passed to Tor. The saved profile/identity is unchanged,
and no new registration is performed. Native relay routing/authentication, Tor
path selection, TCP/DNS-only app routing and UDP rejection remain unchanged.

Tor HTTPS proxy/system verification permits 25 seconds per request within the
existing shared 45-second verification deadline, avoiding the generic 8-second
per-request timeout. This improves slow-network tolerance, not guaranteed throughput.

Regression checks cover route fallback, saved identity preservation and cancellation.
The --tor-speed-test direct|warp diagnostic requires previously accepted consent,
uses the real pinned Tor/native engine, verifies the official Tor exit checker and
independent HTTPS, then measures the same Cloudflare 8 MiB down / 512 KiB up workload.
It uses an isolated proxy, changes no system routes/settings, and cleans up both
processes on completion. Direct mode never falls back to WARP. Results identify
systemTunnel=false; this diagnostic does not prove Windows system-TUN routing.

## Local validation

176 regression checks passed. On the same PC/network, elevated isolated-proxy
benchmarks completed the exact 8 MiB download / 512 KiB upload payloads:

| Transport | Download Mbps | Upload Mbps | HTTPS latency ms | Verified connection seconds |
| --- | ---: | ---: | ---: | ---: |
| Direct Tor | 4.824 | 1.624 | 638.7 | 9.43 |
| Tor via WARP | 8.470 | 1.602 | 415.7 | 17.30 |

WARP preflight rejected the first route and verified 188.114.98.1:500. A separate
elevated production VpnController test verified Tor through both proxy and Windows
system-TUN paths, matched the exit IPs and completed independent system HTTPS.
It disconnected and restored the original settings afterward. No VIP keys or
personal WARP identity were replaced. These are single samples, not proof of a
before/after speed increase. The earlier unelevated direct attempt verified Tor
but did not finish its speed workload; unelevated WARP preflight did not verify.
