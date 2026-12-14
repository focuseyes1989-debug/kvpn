# K VPN Android 1.10.0

- Add a separate VIP Private Server page for invitation-only family access. One activation key binds to one installation's non-exportable Android Keystore identity; administrators control expiry, combined upload/download allowance, enable/disable and device reset.
- Add the borderless crown + VIP header shortcut. Its colour reflects VIP entitlement independently of the selected network. Keep WARP and existing free/imported modes available.
- Add soft glass styling to Connect/Disconnect, Choose network and traffic cards, with red/blue/green connection states and the existing restricted capsule touch area.
- Hide the VIP VPS address from the Android connection screen and redact addresses from VIP connection/import errors. Country/flag and connection verification remain visible. This changes app presentation, not the public network address or the contents of an activation key.
- Import VIP activation keys by paste, text file or camera QR scan. QR decoding runs locally; camera permission is requested when Scan QR code is opened. A scanned key requires an explicit Import confirmation.
- Protect encrypted VIP profile writes when the UI and VPN service refresh concurrently. Keep profiles, signing identity, other network modes and settings across updates.

Validation: 84 Android JVM tests, release lint/build and the existing APK signing certificate passed. On the connected phone, VIP egress/traffic verified, the dedicated page and header were checked in light/dark and landscape, an outside-capsule tap did not connect, and a physical camera QR scan returned to the protected import form without activating the test code. Concurrent encrypted refresh writes were tested on the phone. VPS tests cover device binding, renewal, quota, expiry, revocation and persistent usage. Results are specific to the tested network/device.

Android 8.0+; versionCode 41. Install over the existing app to preserve data. VIP needs a private administrator-issued activation key; no public VIP subscription, payment or server credentials are included. Android uninstall/Keystore reset requires the administrator to reset the VIP device. Rooted/compromised devices and intentional relaying are outside device-lock protection.

VIP client use is documented in VIP-CLIENT-GUIDE.md. Windows is released independently as windows-v1.7.0. Private administration software is not included in this release.
