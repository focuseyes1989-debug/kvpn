param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Test-Path 'signing.properties') { throw 'Signing configuration already exists. Keep the existing key for updates.' }
if (-not $JavaHome) { $JavaHome = Join-Path $env:LOCALAPPDATA 'BookScanTools/jdk-17.0.21+9' }
$keytool = Join-Path $JavaHome 'bin/keytool.exe'
if (-not (Test-Path $keytool)) { throw 'Pass -JavaHome pointing to your JDK 17 installation.' }
New-Item -ItemType Directory -Force 'signing' | Out-Null
if (Test-Path 'signing/kvpn-release.jks') { throw 'A signing key exists already; restore its signing.properties instead.' }
$passwordBytes = New-Object byte[] 32
$random = [Security.Cryptography.RandomNumberGenerator]::Create()
$random.GetBytes($passwordBytes)
$random.Dispose()
$env:KVPN_SIGNING_PASSWORD = [Convert]::ToBase64String($passwordBytes)
try {
    & $keytool -genkeypair -keystore 'signing/kvpn-release.jks' -storetype JKS -alias kvpn -keyalg RSA -keysize 3072 -sigalg SHA256withRSA -validity 10000 -dname 'CN=K VPN, OU=Android, O=K VPN' -storepass:env KVPN_SIGNING_PASSWORD -keypass:env KVPN_SIGNING_PASSWORD
    if ($LASTEXITCODE -ne 0) { throw 'Could not generate the signing key.' }
    @('storeFile=signing/kvpn-release.jks', 'keyAlias=kvpn', "storePassword=$env:KVPN_SIGNING_PASSWORD", "keyPassword=$env:KVPN_SIGNING_PASSWORD") | Set-Content 'signing.properties'
    Write-Output 'Created local release signing key. Keep signing/ and signing.properties private and backed up for future app updates.'
} finally { Remove-Item Env:KVPN_SIGNING_PASSWORD -ErrorAction SilentlyContinue }
