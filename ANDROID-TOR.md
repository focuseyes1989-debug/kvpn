# Android Tor relay transport

Android 1.12.3 improves the protected direct-relay SOCKS bridge. It admits up to
16 relay connections with two workers per relay, uses 64 KiB transfer buffers
and TCP_NODELAY, and preserves the remaining direction after a clean TCP half-close.
Socket errors and disconnect still close both ends. Authentication, physical-network
protection, Tor path selection and TCP/DNS-only routing are unchanged.

These changes apply to direct Tor relay dialing. Tor via WARP uses the native
engine relay listener instead and does not pass through this Java bridge. Neither
mode bypasses Tor for application traffic. No throughput gain is guaranteed.

Regression tests cover a complete 2 MiB download followed by 1 MiB upload after
remote half-close, ten simultaneous bidirectional relay connections, authentication
rejection and cancellation. Unit tests use a local server, not the public Tor network.
