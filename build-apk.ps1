param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (-not $JavaHome) {
    $candidate = Join-Path $env:LOCALAPPDATA 'BookScanTools/jdk-17.0.21+9'
    if (Test-Path "$candidate/bin/java.exe") { $JavaHome = $candidate }
}
if (-not $JavaHome) { throw 'Set JAVA_HOME to a JDK 17 installation, or pass -JavaHome.' }
$env:JAVA_HOME = $JavaHome
if (-not (Test-Path 'local.properties') -and -not $env:ANDROID_HOME) {
    $sdk = Join-Path $env:LOCALAPPDATA 'Android/Sdk'
    if (Test-Path $sdk) { Set-Content 'local.properties' ('sdk.dir=' + $sdk.Replace('\','/')) }
}
if (-not (Test-Path 'signing.properties')) { throw 'Run ./create-signing-key.ps1 once before building a signed release.' }
if (-not (Test-Path 'app/libs/kvpnengine.aar')) { throw 'Build the Android engine first; see android-engine/README.md.' }
$enginePin = (Select-String -Path 'android-engine/artifact.properties' -Pattern '^sha256=').Line.Split('=',2)[1].Trim()
if ((Get-FileHash 'app/libs/kvpnengine.aar' -Algorithm SHA256).Hash.ToLower() -ne $enginePin) { throw 'Android engine checksum mismatch.' }
& ./prepare-lightway-android.ps1
python tools/prepare_psiphon.py $JavaHome
if ($LASTEXITCODE -ne 0) { throw 'Psiphon preparation failed.' }
& ./gradlew.bat :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease --console=plain
if ($LASTEXITCODE -ne 0) { throw 'Build failed. See Gradle output.' }
New-Item -ItemType Directory -Force 'dist' | Out-Null
Copy-Item 'app/build/outputs/apk/release/app-release.apk' 'dist/K-VPN-1.17.10.apk'
python tools/compact_apk.py dist/K-VPN-1.17.10.apk $JavaHome
if ($LASTEXITCODE -ne 0) { throw 'APK compatibility packaging failed.' }
Write-Output "Signed APK: $PSScriptRoot/dist/K-VPN-1.17.10.apk"
