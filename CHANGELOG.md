# Changelog

## 1.1.0

- Built-in Free WARP: connect without manually importing a configuration.
- Create and encrypt a separate WARP identity for each device on first use, using dedicated temporary setup routes.
- Keep optional imported configurations separate from the built-in personal profile.
- Try up to 32 WARP address/port combinations and remember the last verified endpoint.
- Verify actual WARP access over HTTPS before showing Connected.
- Include live transfer counters, a disconnect notification, and K branding.

Validation: signed Android release, eight JVM tests, Android lint, APK signature/alignment checks, and physical-device built-in provisioning and WARP connectivity checks. Additional Android instrumentation tests compile but were not executed because the handset rejected their test APK installation.
