# Android internet speed test (1.9.2)

Open the speedometer icon or Settings → Internet speed test. Start test runs three HTTPS latency probes, an 8 MiB download and a 512 KiB upload against Cloudflare. The initial view focuses on the speed figure, unit and control; route and measured data are available under More details. Mbps is decimal megabits per second. HTTPS latency includes connection/server overhead and is not ICMP ping. These short, single-connection samples estimate the path to Cloudflare rather than maximum ISP speed.

Connected VPN modes pin requests to the app-owned Android VPN network. DNS-only uses system split routing, preserving its configured encrypted DNS while ordinary traffic keeps its original internet route. Otherwise the system active connection is used. Connection/session changes abort the run instead of mixing routes. Completed phases remain visible when another phase fails. Upload speed requires a successful server response.

Cancel, dialog dismissal, activity pause/destruction and a one-minute deadline stop the active request. Executors and timers are closed. Tests are user-started, with no background scheduling or stored history. Existing VPN profiles/settings and the battery work are retained. HTTPS/TCP overhead is additional to the 8.5 MiB payload cap.

Provider reference: [Cloudflare measurement endpoints](https://developers.cloudflare.com/network-quality/reference/measurement-endpoints/). External endpoint availability can change; server errors and timeouts are shown.

Validation: 76 JVM tests and release lint/build passed. Tests cover units, payload limits, cancellation, route-change abort, incomplete responses, server failures and blocked-read deadline cleanup. On the phone, the final ordinary Wi-Fi test completed with 11.5 Mbps download, 11.8 Mbps upload and 117.5 ms HTTPS latency (8.50 MiB). Cancel was verified through the real dialog. The final WARP test completed with 9.9 Mbps download, 7.3 Mbps upload and 119.3 ms HTTPS latency, using 8.50 MiB.

The final DNS-only phone test also completed: 11.6 Mbps download, 8.5 Mbps upload and 239.7 ms HTTPS latency. The DNS connection stayed active. Results are individual samples, not guaranteed line speeds.

Minimal UI: a large live download figure with Mbps and one circular start/stop/retry control. Upload, HTTPS latency, transferred data and the measurement explanation are collapsed under More details. Light/dark colors follow the app theme. Live estimates are separate from completed results, so an interrupted download does not become a final speed. On-device checks covered completion (12.0 Mbps), details expansion, retry/stop and both themes.

UI cleanup: removed the initial download caption, ready message, provider/budget caption and IP caption. Completed tests have no extra status caption; progress/errors remain visible while relevant. The retry arrow now follows the clockwise arc and meets its endpoint. Build/lint and a real-device start/stop/retry check passed.
