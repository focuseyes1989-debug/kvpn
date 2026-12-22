$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot -Parent
$cache=Join-Path $root 'work/lightway'
New-Item -ItemType Directory -Force $cache | Out-Null
function FetchVerified($url,$path,$hash){
    if(-not(Test-Path $path)){Invoke-WebRequest $url -OutFile $path}
    if((Get-FileHash $path -Algorithm SHA256).Hash -ne $hash){throw "Lightway dependency checksum mismatch: $path"}
}
FetchVerified 'https://github.com/expressvpn/lightway/releases/download/lightway-nightly/lightway-client-x86_64-pc-windows-msvc-wolfssl.exe' (Join-Path $cache 'lightway-client-x86_64-pc-windows-msvc-wolfssl.exe') '8EAF368781B6C3999026A7513054896ED36DA4C5F1352B797B20415212A341CF'
FetchVerified 'https://www.wintun.net/builds/wintun-0.14.1.zip' (Join-Path $cache 'wintun.zip') '07C256185D6EE3652E09FA55C0B673E2624B565E02C4B9091C79CA7D2F24EF51'
Expand-Archive (Join-Path $cache 'wintun.zip') (Join-Path $cache 'wintun') -Force
Copy-Item (Join-Path $PSScriptRoot 'LIGHTWAY-LICENSE.txt') (Join-Path $cache 'LICENSE') -Force
