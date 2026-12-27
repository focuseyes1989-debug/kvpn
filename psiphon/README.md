# Private Psiphon transport

Android uses the official PsiphonTunnel 2.0.44 AAR from the commit and SHA-256 in `artifact.properties`. It connects only to an administrator-imported `TargetServerEntry`; public server-list fetching is disabled. No private server entry is shipped in source or APK assets.

The official library and K VPN's existing engine both contain the same Go Java reference-runtime ABI. Their normalized `javap -c -p` output differs in `go.Seq` only in the library-load name and the visibility of `destroyRef` (the engine's public method is a compatible superset). The Psi transport runs in the app-private `:psiphon` process, while the existing TUN engine remains in `:free`.

`tools/prepare_psiphon.py <JDK-17-directory>` verifies both upstream artifacts, removes the duplicate Go Java classes from the Psiphon AAR and adapts the engine's single `go.Seq` initializer to call `GoRuntimeLibrary.name()`. That selector loads `gojni` only in `:psiphon` and `kvpnengine` elsewhere. Native binaries and authentication code are not modified. The build-only ASM adapter uses the pinned JDK 17 toolchain. Never load both Go native engines into one process.

The non-exported bound service loads the encrypted private profile itself; credentials do not cross its Messenger IPC. The parent VPN owns the only Android TUN and forwards TCP/DNS through the child service's loopback SOCKS proxy. Child transport sockets call `VpnService.protect`. Unsupported UDP is rejected instead of bypassing the tunnel. Imported profiles are not Manager licenses and do not provide device lock, expiry or data allowance.

Run `build-apk.ps1` to prepare artifacts, test, lint and package. If needed, `tools/compact_apk.py` re-compresses unchanged ZIP entries, aligns the APK and re-signs it with the existing certificate, preserving the older updater's 100 MiB limit. Signing secrets are passed only through the child process environment.

Psiphon tunnel-core is GPL-3.0; see https://github.com/Psiphon-Labs/psiphon-tunnel-core and the shipped GPL-3.0 text. The server was initially verified using official binaries from commit `5ef8dc79dc7cb19b0db998bbe6c595e856f49439`; its generated configuration is an example requiring private deployment hardening, not a public turnkey server configuration. Operational deployment files and credentials remain outside version control.

## Windows

Windows VIP uses the official Windows ConsoleClient (`windows/psiphon-tunnel-core-i686.exe`) from that same pinned binaries commit. SHA-256: `1e211bdd7a584faa9f9bad345595ed57249e6b867d17bb5da4c70a6f0e041db4`. The upstream 32-bit helper runs as a child of the x64 app. `windows/prepare-psiphon.ps1` verifies it before embedding; runtime extraction verifies the same hash again. The executable is renamed `kvpn-psiphon.exe` and guarded by an owned Windows job, with no shell or visible console.

Import JSON, a raw hex server entry, or a `psiphon://` bundle in VIP → Psiphon → Import profile. The durable imported profile is DPAPI encrypted. The native core's data and temporary startup configuration live in a current-user/SYSTEM-only directory; the temporary configuration is removed once the native tunnel starts or fails. Native notices are consumed in memory and never written to a diagnostic log. Public discovery is disabled.

The existing sing-box TUN forwards TCP and DNS into the child's loopback SOCKS listener. A direct exception requires all of the exact child executable path, imported public VPS IPv4, and imported OSSH/TLS-OSSH TCP ports; arbitrary app traffic has no direct final route. Other UDP is rejected. Proxy and system HTTPS must both report the imported server's expected exit before Connected. This is an imported private profile, with no Manager device lock, expiry, or data allowance.

`windows/build-windows.ps1` prepares and packages the runtime and original notices. `--self-test` checks parsing and actual engine schemas, while `--psiphon-test <private-profile-file>` verifies a proxy without changing routes or saved profiles. System-tunnel testing requires the normal user notice and Windows administrator approval. No actual server entry belongs in source, tests, ZIPs or public release assets.


## Managed device access

Android 1.17.0, Windows 1.13.0 and Manager 1.9.0 additionally support a separate managed Psiphon key. Manager creates a `psiphon` license whose expiry begins at creation. Activation binds a `kvip://` code to the existing installation's non-exportable identity; copying that code to another installation is rejected. Import this key in VIP → Managed Psiphon, keeping raw-profile imports separate.

A separately generated OSSH entry explicitly permits its authenticated loopback upstream proxy. Its backend listens only on VPS loopback, with different credentials from raw/public Psiphon. The existing pinned mutual-TLS gateway dispatches `psiphon` licenses to that fixed backend and meters combined inner upload/download bytes transactionally. Expiry, quota, disable and reset are enforced on the VPS; client refresh and tunnel-loss detection update the UI. There is no raw public listener for managed credentials. Native/private account data stays out of public release assets.

Validation: 43 server tests, Android live expected-exit/HTTPS/quota-cut/no-overrun checks, cross-installation denial from Windows, and administrator-approved Windows system TUN/expected-exit/HTTPS browsing/upload with client/server counters. The isolated Android test allowance was restored to unlimited without resetting usage and refreshed on the phone. This is functional connection testing, not a speed benchmark.
