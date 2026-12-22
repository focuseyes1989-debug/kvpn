$ErrorActionPreference='Stop'
$cache=Join-Path $PSScriptRoot 'work/lightway/lightway-wolfssl-release.aar'
if(-not(Test-Path $cache)){New-Item -ItemType Directory -Force (Split-Path $cache) | Out-Null;Invoke-WebRequest 'https://github.com/expressvpn/lightway/releases/download/lightway-nightly/lightway-wolfssl-release.aar' -OutFile $cache}
if((Get-FileHash $cache -Algorithm SHA256).Hash -ne 'A221153205499286EC91E3DC25CADD18BE67F364CC1A39BE91E1FBC711A8E77B'){throw 'Lightway Android artifact checksum mismatch.'}
Copy-Item $cache (Join-Path $PSScriptRoot 'app/libs/lightway.aar') -Force
