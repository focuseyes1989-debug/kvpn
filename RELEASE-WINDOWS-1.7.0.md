# K VPN Windows 1.7.0

- Add invitation-only VIP Private Server mode with device-bound mutual TLS, a non-exportable Windows CNG signing identity and encrypted local profile storage.
- Import an administrator-issued kvip:// activation key. One key binds to one installation; expiry, shared upload/download quota, enable/disable and device reset are enforced by the private server.
- Add a dedicated VIP page showing access, expiry and usage, with import/select/refresh actions. The header crown shows VIP entitlement independently of the chosen connection mode; the ordinary network/country picker remains separate.
- Preserve WARP, free modes, saved profiles, tray behaviour and the existing verified update installer. VIP uses a restricted authenticated loopback bridge; signing keys do not enter the native engine configuration.

Validation: release build and 139 existing checks passed, including window construction and update-package validation. A live isolated VIP proxy verified non-exportable CNG storage, rejection of a second device, mutual TLS, VPS egress, independent HTTPS and advancing server usage in about 2.8 seconds on the test network. This test did not change the PC's existing system WARP connection; full-system Windows VIP was not re-tested for this device-bound build. The VPS also passed 19 binding/quota/expiry/revocation/persistence tests.

Windows 10/11 x64. Extract the complete ZIP and run K VPN.exe, or use Check for updates. Local AppData profiles/settings survive updates. Administrator permission is required for the system VPN interface; the executable retains the project's existing unsigned-publisher status. VIP requires a private activation key. Copying the ZIP does not copy a usable device signing identity; a replacement Windows installation/user may need administrator device reset. This is not protection against a compromised administrator/root account or intentional traffic relaying.

This release does not include the Android-only soft glass redesign, camera QR scanner or VIP-address display hiding. Android remains the repository's global Latest release so existing Android updaters select the correct APK.
