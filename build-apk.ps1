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
& ./gradlew.bat testDebugUnitTest lintRelease assembleRelease --console=plain
if ($LASTEXITCODE -ne 0) { throw 'Build failed. See Gradle output.' }
New-Item -ItemType Directory -Force 'dist' | Out-Null
Copy-Item 'app/build/outputs/apk/release/app-release.apk' 'dist/K-VPN-1.1.0.apk'
Write-Output "Signed APK: $PSScriptRoot/dist/K-VPN-1.1.0.apk"
