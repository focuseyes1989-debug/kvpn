# Private VIP access in K VPN

VIP is optional invitation-only access to a private server. WARP and the existing
free VPN modes remain available without a VIP activation key.

## Activate a device

1. Ask your administrator for a private `kvip://` activation key or QR code.
2. Open the crown + VIP shortcut at the top left of K VPN, then **Import VIP key**.
3. Android supports paste, a text file and **Scan QR code**. Camera permission is
   requested only for scanning. QR decoding stays on the device; camera frames
   are not saved/uploaded. Scan results fill the protected form; press **Import**
   explicitly to activate. Unrelated QR URLs are rejected and never opened.
4. Windows supports pasting the activation key. Review the private-server notice
   and connect. Connected appears after HTTPS verification succeeds.

One key binds to one installation's non-exportable signing identity. Sending an
already-activated key to another device does not give it access. Share unused
activation codes privately: the first device to activate receives the binding.

## Access, expiry and data

The dedicated VIP page shows access state, expiry, used/remaining data and device
binding. Gold VIP in the header means the saved licence is active, independently
of the selected connection mode. Refresh checks the private server again; network
failures may leave saved details visible.

Expiry starts when the administrator creates the key. The allowance combines
upload and download; it measures inner tunnel bytes, including protocol overhead,
rather than exact ISP-billed traffic. The administrator can extend access, change
data allowance, disable access or reset a device. The server enforces limits even
while a connection is active.

App updates preserve profiles/settings and the signing identity. An Android
uninstall/factory reset or a replacement Windows installation/user can lose that
identity: ask the administrator for a device reset and new activation code. A
reset preserves the original expiry and consumed data unless changed separately.

## Privacy and limits

Private-server operators can observe connection metadata and plaintext traffic;
use HTTPS. VIP availability depends on that private server and the current network.
No subscription, public VIP key or administrator credentials are bundled in the
client APK/ZIP.

Android hides the VIP server address on the connection screen, retaining country
and flag. This is a display choice: it does not hide the server/exit address from
network tools, IP-check services or a recipient inspecting an activation key.
The device lock is not protection against rooted/compromised devices, administrator
key extraction or intentional relaying from an authorized device.

## Managed Lightway

Android 1.12.0 and Windows 1.8.5 add a separate Lightway card on the VIP page.
Import the administrator-issued Lightway activation key there, then choose Use
and Connect. Android also accepts QR scanning. Each key binds to one installation;
use separate keys for a phone and PC. Existing managed VIP keys remain in their
original slot. Updates preserve both slots and device identity.

Lightway TCP travels through the authenticated private gateway. Expiry, combined
upload/download allowance, disable and device reset are enforced server-side.
Connected requires the native session and routed HTTPS to verify. This release
does not provide an always-on kill switch. Windows requires IPv4 connectivity;
Android blocks unsupported IPv6 while its Lightway tunnel is active.
