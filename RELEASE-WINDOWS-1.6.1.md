# K VPN Windows 1.6.1

- Prioritize the saved WARP host on UDP port 500, then other port-500 routes. Retain the exact saved endpoint and alternate-port fallbacks.
- Share one six-second discovery deadline across engine startup, proxy verification and Windows system-tunnel verification. Add twelve-second patient retries for slower networks.
- Bound each profile search, preserve user cancellation, clean up failed engines and stop retrying when Windows denies network access.
- Keep personal/imported profiles, settings and the existing recovery flow. No persistent keepalive changes or background route probing were added.

Validation: Release build and 136 self-checks passed, including the final ZIP's updater extraction checks, deadline expiry, cancellation, route ordering and IPv6 handling. Live Windows testing verified `188.114.99.1:500`, with about 0.94 seconds from the controller's Connecting state to Connected, excluding UAC approval. The system HTTPS trace returned `warp=on`, the KVPN adapter was Up, and independent HTTPS returned HTTP 200. This is one measurement on the current network; connection times and service availability vary.

Download the x64 ZIP, extract the complete folder and open `K VPN.exe`, or use the Windows app's Check for updates. Profiles and settings are stored separately in Local AppData and survive an update. Windows may request administrator permission to create the VPN interface. Windows 10/11 x64. The executable retains the project's existing unsigned-publisher status.

This is the Windows release channel. Android remains v1.9.4.
