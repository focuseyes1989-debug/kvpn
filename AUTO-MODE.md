# Auto mode — Android 1.13.0 / Windows 1.9.0

Choose network → Auto · WARP → REALITY is an opt-in selection. Existing standalone modes remain separate. Opening/cancelling the chooser retains the connection; choosing Auto uses the existing disconnect-before-selection flow.

Auto first uses the selected WARP profile and device setup. The last verified endpoint is tried first, with UDP 500 and alternate-port diversity early in the search. Android Auto uses 30-second discovery and 40-second patient-search windows, without launching repeated recovery registration after an existing profile fails. Registration, setup and teardown can add time. Windows shares a 45-second cancellation budget across the WARP attempt. Existing standalone WARP recovery behavior is retained.

If WARP cannot verify, its engine/interface is stopped before the existing public VLESS + REALITY directory connection path runs. REALITY uses the last selected public REALITY country; AUTO tries SG, JP and HK. This version uses the public directory rather than automatically using VIP or imported private keys. The profile, key cache and selected Auto mode are kept; the actual active protocol is separately tracked. Android IPC publishes that protocol to the UI. Windows invalidates an earlier location lookup when moving to fallback. The UI shows WARP VERIFIED or REALITY VERIFIED, with a matching active-protocol caption.

First Connect shows a combined WARP/public-provider notice. Only the user can accept it. Public independent server operators and logging policies are unknown, country/availability can vary, and HTTPS is recommended. Cancellation applies to the whole attempt and never triggers fallback. Known Windows engine access denial is propagated rather than treated as network failure. Both protocols require existing authenticated HTTPS verification before Connected. No direct connection is reported as VPN success.

This is connection-time fallback, not continuous transport failover, a MASQUE implementation, or an always-on kill switch. UDP-blocked ISP behavior cannot be guaranteed without testing that connection. Profiles, VIP activation and settings are retained across the signed update.

## Validation

- Android: 102 JVM tests passed, including port diversity, preserved manual routes, teardown ordering, cancellation during WARP/teardown, failed verification and unexpected-error propagation. Release build/lint completed; APK signing and alignment verified.
- Redmi: user accepted the actual Auto notice. Auto verified WARP on the current Wi-Fi in about 2.27 seconds at the saved port-500 endpoint. The test disconnected successfully.
- Redmi controlled failure: temporarily set the existing personal profile's endpoint to unreachable TEST-NET 192.0.2.1:500 and disabled automatic endpoint search. The same real Auto connection moved from failed WARP to verified REALITY. Afterwards the exact original personal profile and endpoint-selection setting were restored and asserted. Auto remained selected, disconnected. This simulates route failure; it does not prove connectivity on the unavailable blocked ISP.
- Windows: Release publish completed with no compiler errors/warnings; 177 self-checks passed, including timeout/cancellation/failure fallback, known access-denial handling, existing protocol schemas and final ZIP updater extraction. Live Windows Auto connection testing has not been performed for this change.
