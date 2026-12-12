# Tor Android wrapper (upstream Java, Android 8 compatibility)

Version: `info.guardianproject:tor-android:0.4.9.18.1`.
Source: https://github.com/guardianproject/tor-android

The official AAR ships Java 24 class files and requires compile SDK 37.2 in its
metadata. K VPN compiles the Java service and control-library sources
with its existing JDK 17 / Android 35 toolchain. The service uses the API-1 `FileObserver(String)` constructor instead of the
upstream API-29 `FileObserver(File)` constructor, preserving Android 8 support.
That is the only source change; it does not alter the native Tor runtime. The unused Kotlin GeoIP helper is not included; K VPN does not
offer forced Tor exit countries. `BuildConfig.java` is the upstream version file.

The **native Tor runtime is not modified**. `app:extractTorNative` resolves the
official Maven Central AAR, verifies its SHA-256 and extracts only its JNI `.so`
files into the ignored build directory. The AAR's Java classes/resources and
Gradle SDK requirements are not app dependencies. Native ABIs: arm64-v8a,
armeabi-v7a, x86_64. The application filters out x86 to avoid a missing Tor runtime.

Pinned inputs:

- AAR: https://repo.maven.apache.org/maven2/info/guardianproject/tor-android/0.4.9.18.1/tor-android-0.4.9.18.1.aar
  SHA-256 `85083f2e4dcffdda46849b10cda81cbfaf7e484fb0fad3c23b91ee5f7c9ab061`
- Java sources from: https://repo.maven.apache.org/maven2/info/guardianproject/tor-android/0.4.9.18.1/tor-android-0.4.9.18.1-sources.jar
  SHA-256 `b86165ca7c0736e069532f3457708ba80e511dcbdf4a8a473fd519a55db50423`

License: upstream BSD/component notices in `LICENSE` and packaged app assets
`Tor-Android-LICENSE.txt` / `Tor-LICENSE.txt`. Preserve upstream copyright headers.
No Psiphon code or network credentials are involved.
