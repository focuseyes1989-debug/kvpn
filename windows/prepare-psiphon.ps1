$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot -Parent
$runtime=Join-Path $root 'work/windows-psiphon/runtime'
New-Item -ItemType Directory -Force $runtime | Out-Null
$binary=Join-Path $runtime 'psiphon.exe'
$hash='1E211BDD7A584FAA9F9BAD345595ED57249E6B867D17BB5DA4C70A6F0E041DB4'
if(-not(Test-Path $binary)){
    $temp=$binary+'.tmp'
    Invoke-WebRequest 'https://raw.githubusercontent.com/Psiphon-Labs/psiphon-tunnel-core-binaries/5ef8dc79dc7cb19b0db998bbe6c595e856f49439/windows/psiphon-tunnel-core-i686.exe' -OutFile $temp
    if((Get-FileHash $temp -Algorithm SHA256).Hash -ne $hash){throw 'Psiphon runtime checksum mismatch.'}
    Move-Item -LiteralPath $temp -Destination $binary
}
if((Get-FileHash $binary -Algorithm SHA256).Hash -ne $hash){throw 'Psiphon runtime checksum mismatch.'}
