# VIP private OpenVPN UDP

Local Android 1.14.0 / Windows 1.10.0 builds add a separate OpenVPN UDP card to the VIP page. Import the administrator's `.ovpn` file, select Use, then explicitly Connect and accept the private-server notice. Importing does not replace the personal WARP profile.

Profiles require inline CA, client certificate, private key, tls-crypt or per-client tls-crypt-v2 key, UDP, AES-GCM, TLS 1.2 or newer, and explicit server certificate/name verification. Scripts, plugins, password files, compression, TCP and private remote addresses are rejected. Imported credentials use the existing encrypted profile stores and are excluded from release packages. The application hides the private server address in its connection display.

This is a certificate profile, not a managed activation key: it can be copied to another device. Manager device locking, expiry controls and data allowances do not apply. Administrators must issue separate certificates and revoke lost certificates through the CA. Client certificate expiry still applies.

The dedicated VPS service is `openvpn-server@kvpn-vip-udp` on UDP 8443, with a separate PKI, tunnel subnet and scoped forwarding/NAT service. Existing router VPN and other VIP services are retained. The deployed service uses tls-crypt-v2. Private profiles and provisioning material remain under the ignored `private/vip-openvpn` directory. Do not upload these files to GitHub.

Validation: real Windows parser/native-engine isolated proxy checks reached the expected VPS exit and HTTPS. Redmi device testing also passed: actual private-profile import, user consent, connected tunnel, expected VPS exit, HTTPS, hidden server IP in the UI and unchanged personal WARP profile. The test disconnected its tunnel afterward. Earlier reconnect probes were intermittent; stable reconnect performance is not established. No throughput improvement is claimed. IPv6 is blocked by this mode; IPv4 traffic and DNS use the tunnel. The CA administrator must maintain CRL validity and certificate renewals.

Subsequent Redmi reconnect benchmark passed 3/3 consecutive attempts on the current Wi-Fi: 1.800, 1.773 and 2.774 seconds. The existing Cloudflare HTTPS single-connection quick test (8 MiB down / 512 KiB up each round) measured 8.590/3.223, 11.299/8.981 and 9.445/6.372 Mbps down/up; HTTPS latency was 200.9, 113.2 and 105.2 ms. The original WARP profile was retained and the tunnel disconnected at completion. These short samples do not establish long-term reliability, performance on other ISPs or a gain over a direct-internet baseline.
