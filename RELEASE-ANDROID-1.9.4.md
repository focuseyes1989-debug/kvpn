# K VPN Android 1.9.4

- Prioritize UDP port 500 during automatic WARP route discovery and remember the verified working endpoint.
- Shorten failed-route verification waits with shared elapsed-time deadlines, while keeping a slower-network retry and other port fallbacks.
- Defer profile recovery until route discovery finishes. Manual endpoint selection, saved profiles and import settings are preserved.
- Make the connect switch about 10% smaller. The blue connecting thumb stays at the left, where the red disconnected thumb appears; it moves right after verification succeeds.
- Update the website's Android download, release notes and checksum links to this version.

Validation: 80 JVM tests passed; release lint/build and APK signature verification passed. On the connected Android phone, a saved port-500 route verified in about 2.2 seconds (the UI showed Connected at the first 5.3-second observation). An intentionally unreachable route was skipped after about 5.9 seconds; the next port-500 route verified in about 8 seconds total. Times vary with network conditions; first-time provisioning, all fallbacks and profile recovery were not re-tested in this change.

Install the signed APK over the existing app to retain profiles and settings. Android versionCode: 40. Android 8.0 or newer. The Windows release channel remains 1.6.0.
