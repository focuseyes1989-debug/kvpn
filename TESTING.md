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
