# K VPN Android 1.10.3

- Apply HyperOS-inspired Soft Light Glass to the connection switch, traffic cards, network chooser, VIP page, forms and speed-test dialog. Add frosted background sampling, layered highlights and touch feedback while keeping the header icons borderless.
- Match the wallpaper to the launcher's cyan, blue, purple, pink and orange palette. Retain the decorative network globe; remove the previous blue wave. Glass samples only the app's generated wallpaper and uses a bounded bitmap cache.
- Keep the disconnected/connecting/connected red, blue and green states, moving switch thumb and existing capsule-only touch area.
- Remove the idle “Tap to connect” caption and VIP managed-allowance caption from the main screen. Keep connection progress and the connected timer. Place update installation notifications in the bottom footer in portrait and landscape.
- Preserve WARP, DNS-only, Tor, OpenVPN, Shadowsocks, REALITY, VIP profiles, administrator-issued device access, theme and settings when updating over the existing app.

Validation: 84 Android JVM tests, release lint and signed release build passed. Physical-device checks covered both themes, portrait/landscape, an outside-switch tap staying disconnected, the network picker, VIP entitlement and the speed-test dialog. The original light-theme and rotation settings were restored after testing.

Android 8.0+; versionCode 44. Install over the existing app to preserve profiles and settings. Android's installer still requires user approval. This release contains the Android client only; Windows and the separate private VIP Manager are released independently.
