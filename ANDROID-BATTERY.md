# Android battery improvements (included in 1.9.2)

Connection transports, foreground VPN ownership, WARP 25-second persistent keepalive and automatic profile recovery are retained. No connected-state partial wake lock or battery-optimization exemption is introduced.

UI counters refresh every two seconds while connected. A signature-protected, expiring ten-second visibility lease is renewed only while the activity is resumed. Screen-off, paused or killed UI clients use a thirty-second service monitor without periodic traffic-counter reads or unchanged state broadcasts. The notification is rewritten only when its displayed state changes. Resume requests an immediate snapshot. Connecting/stopping states still use a one-second monitor, and network-loss/revocation callbacks request immediate handling. The setup wake lock is released on leaving Connecting. Connecting no longer forces the display to remain on; hidden loading animation does not schedule redraws.

69 unit tests and release lint/build passed. A native-process device test is prepared for WARP and DNS-only: 65 seconds with screen off and no traffic/polling, unchanged connection/network identity, no setup wake lock, at most four monitor runs, no periodic counter samples/notification rewrites, followed by a live HTTPS/DNS check.

A normal-app WARP test passed: after 75 seconds with the screen off, the VPN network identity was unchanged, the native foreground service remained active, and no KVPN setup wake lock was held. This test used the normal Connect button, not instrumentation. The signed preview was installed over the existing app; profile/settings data was retained.

Detailed automated screen-off/counter sampling tests for WARP and DNS-only remain pending: Xiaomi rejected the separate test-helper installation with INSTALL_FAILED_USER_RESTRICTED. This is not a measured battery percentage improvement, and short USB-connected tests cannot establish all-day battery life or every vendor's deep-sleep policy.
