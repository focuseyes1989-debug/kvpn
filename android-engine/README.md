# Android Free VPN engine

The bridge attaches an aggregate ConnectionTracker before starting the engine. Downloaded()/Uploaded() expose atomic routed-application byte totals for TCP, packet connections and flow forwarding. It retains only counters, not connection/destination history. Totals are scoped to an engine instance and reset for each new instance; outer VPN encapsulation and intercepted DNS control traffic are not billing-accounted. The Java service samples these values in the isolated :free process and sends numeric totals over signature-protected IPC. No network statistics API/server is enabled.

Pinned upstream: sing-box v1.14.8, commit b5576563db0e9cd475f2140d40c269e99dab0085 (GPL-3.0-or-later). The bridge receives a borrowed Android VpnService TUN FD, duplicates it for engine ownership and protects transport sockets through VpnService.protect. Configurations remain in memory. There is no command server or shell interface.

Build on Linux with Go 1.26.0, JDK 17, Android SDK and an installed NDK:

```
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/<installed-version>"
go install github.com/sagernet/gomobile/cmd/gobind@v0.1.12
go install github.com/sagernet/gomobile/cmd/gomobile@v0.1.12
gomobile init
go mod tidy
go get github.com/sagernet/gomobile/bind@v0.1.12
gomobile bind -target=android -androidapi=26 -javapkg=com.kvpn -libname=kvpnengine -tags=with_gvisor,with_openvpn,with_wireguard,with_utls -trimpath -ldflags="-s -w" -o kvpnengine.aar .
```

Copy kvpnengine.aar to app/libs/ before building the Android APK. The Android VPN engine GitHub Actions workflow reproduces this build and supplies the AAR, SHA-256 and resolved module checksums. All four Android ABIs are built. The with_utls build tag enables the REALITY client TLS implementation used by imported VLESS profiles. VLESS and Shadowsocks outbound registries are included by upstream defaults.

The checked-in artifact.properties records the trusted CI build SHA-256. build-apk.ps1 verifies the local AAR against this pin. Rebuilding with a different NDK/toolchain may produce a different binary; review and update the pin after verifying your own source build. The final app APK uses compressed/extracted JNI libraries to stay below older clients' update size limit.
