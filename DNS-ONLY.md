# DNS-only mode

Android 1.9.0 / Windows 1.6.0. Choose **1.1.1.1 · DNS only** in Choose network. Disconnect before changing modes. WARP and existing profiles remain available.

Only synthetic DNS destinations (172.29.91.2/32 and fdfe:dcba:9911::2/128) are routed into the DNS TUN. Queries are intercepted and forwarded to Cloudflare 1.1.1.1 over HTTPS with normal certificate validation. There is no plaintext resolver fallback and no WARP profile registration. Unexpected non-DNS traffic inside this TUN is rejected. Normal internet traffic retains its original route and public IP. This mode does not select a country or hide the IP.

Android uses its existing isolated native service, socket protection and explicit IPv4/IPv6 host routes. It does not load the native engine in the WireGuard process. Windows uses a temporary Wintun interface with host routes and native DNS hijacking; it does not rewrite physical-adapter DNS settings. Interface DNS/routes are removed with the engine. Windows gVisor is explicit because the system stack requires a larger prefix. Windows strict DNS routing prevents plain DNS on other interfaces while connected; it is not a full traffic kill switch.

Private DNS, browser secure DNS and apps supplying their own resolver may bypass the system DNS setting. Always-on VPN lockdown may block traffic outside a split tunnel; disable lockdown or use full WARP in that situation. IPv6 ordinary traffic is allowed outside the Android DNS TUN. DNS-only traffic totals are not presented as VPN download/upload totals.

Connected is shown only after a DNS request to the synthetic resolver receives a valid matching answer. Android does not request exit-IP geolocation in this mode. Disconnect/failed startup removes the tunnel; profiles and unrelated settings are retained.

Validation: Android unit/config checks, release lint and signed build; physical-device DNS resolution, absence of default routes, ordinary TCP bypass and disconnect cleanup. Windows schema/self-checks plus elevated live DNS/system resolution, independent HTTPS, unchanged public IP and engine cleanup. Android: 67 unit tests and 6 physical-device tests passed. Windows: 116 self-checks, including packaged updater extraction, passed.

Android WARP repair: WARP now uses the existing isolated native WireGuard endpoint rather than a second backend and loopback reserved-byte relay. Profile recovery still commits only a verified replacement and retains imported profiles. WARP checks HTTPS through its owned VPN network, and its traffic counters arrive through signature-protected IPC. The app forwards imported-profile selection and automatic endpoint settings to the native owner. Legacy service entry points delegate to it as well.

Physical-device validation includes selecting DNS-only → WARP → DNS-only → WARP through the real network picker, verifying encrypted DNS / WARP trace each time, WARP traffic counters and a stable profile identity across the switches. DNS-only has a globe icon, matching card height, padding, arrow and light/dark tint. The initial WARP failure and unsuccessful investigation builds are superseded by these successful switching checks.

Mode switching prefers the active owned VPN with the correct split/full-route shape, then the newest matching network, and waits for Android route publication before probing WARP. Recovery cooldown metadata is migrated to a separate preference file so profile-selection writes cannot reset it.
