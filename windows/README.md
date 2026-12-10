# K VPN for Windows

Native WPF client for Windows 10/11 x64. Light is the default, with an icon-only theme switch, fixed-size 3D circular connect button, red/blue/green connection states, verified WARP status, duration, route, IP country, optional configuration import and per-PC encrypted profiles.

Extract the complete ZIP to a folder and open `K VPN.exe`. Click Connect, accept the Free WARP terms, and approve Windows UAC. Close or disconnect other VPNs first. The app must stay open; closing it disconnects its owned tunnel. The first connection finds a public setup route, creates a personal WARP identity for this Windows user, then verifies it through the full-system tunnel before saving. Subsequent connections reuse it. Failed built-in profiles can be regenerated with a persistent 30-minute registration cooldown. Imported profiles are never replaced automatically.

Profiles are protected with Windows DPAPI CurrentUser in `%LOCALAPPDATA%\K VPN`. Private engine configuration is sent through standard input, not written to disk. The bundled engine hash is checked before launch. A Windows Job object closes the owned engine if the app exits unexpectedly. No always-on kill switch is claimed. Country lookup sends one request over the VPN to ipwho.is; its IP geolocation is an estimate. No developer telemetry.

Cloudflare WARP is an external service and third-party registration is best effort. Setup identities are intentionally public and used only for provisioning. K VPN is not affiliated with Cloudflare or SagerNet. Cloudflare terms: https://www.cloudflare.com/application/terms/ ; privacy: https://www.cloudflare.com/application/privacypolicy/ .

The Windows EXE currently has no commercial code-signing certificate. Do not bypass Windows security blocks; obtain a trusted signed build if your organization's policy requires one.

Build with the .NET 10 SDK: `powershell -File windows/build-windows.ps1`. The script downloads the pinned upstream engine and checks the official GitHub release digest. The Windows package is separate from Android APK releases. Run `K VPN.exe --self-test` to validate config schemas, profile parsing, DPAPI storage and engine process cleanup. It writes a summary beside the executable and makes no system-route changes.

Source: https://github.com/focuseyes1989-debug/kvpn/tree/main/windows
