param([string]$Runtime='win-x64',[string]$OutputDirectory='')
$ErrorActionPreference='Stop'
if($Runtime -ne 'win-x64'){throw 'This release supports Windows x64 only.'}
$root=Split-Path $PSScriptRoot -Parent
& (Join-Path $PSScriptRoot 'prepare-tor.ps1')
& (Join-Path $PSScriptRoot 'prepare-lightway.ps1')
& (Join-Path $PSScriptRoot 'prepare-psiphon.ps1')
$cache=Join-Path $root 'work/windows-engine'
$archive=Join-Path $cache 'sing-box.zip'
New-Item -ItemType Directory -Force $cache | Out-Null
if(-not(Test-Path $archive)){Invoke-WebRequest 'https://github.com/SagerNet/sing-box/releases/download/v1.14.8/sing-box-1.14.8-windows-amd64.zip' -OutFile $archive}
if((Get-FileHash $archive -Algorithm SHA256).Hash -ne '2D92EEBBFE43CBA7830EABAC506309A97BF7BA6B2E8BA54543DC49BAF3FB84F6'){throw 'Engine archive checksum mismatch.'}
Expand-Archive $archive (Join-Path $cache 'extracted') -Force
$engine=Join-Path $cache 'extracted/sing-box-1.14.8-windows-amd64'
$output=if($OutputDirectory){$OutputDirectory}else{Join-Path $root 'dist/K-VPN-Windows-1.14.4'}
& dotnet publish (Join-Path $PSScriptRoot 'KVpn.Windows/KVpn.Windows.csproj') -c Release -r $Runtime --self-contained true -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true -p:DebugType=None -p:DebugSymbols=false -o $output --nologo
if($LASTEXITCODE -ne 0){throw 'Windows publish failed.'}
New-Item -ItemType Directory -Force (Join-Path $output 'engine') | Out-Null
Copy-Item (Join-Path $engine 'sing-box.exe') (Join-Path $output 'engine')
Copy-Item (Join-Path $engine 'LICENSE') (Join-Path $output 'engine/LICENSE.txt')
Copy-Item (Join-Path $PSScriptRoot 'README.md') (Join-Path $output 'README.txt')
Copy-Item (Join-Path $PSScriptRoot 'THIRD-PARTY.txt') $output
Get-Content (Join-Path $root 'work/windows-tor/TOR-NOTICES.txt') | Add-Content (Join-Path $output 'THIRD-PARTY.txt')
Get-Content (Join-Path $root 'app/src/main/assets/Psiphon-NOTICES.txt') | Add-Content (Join-Path $output 'THIRD-PARTY.txt')
Copy-Item (Join-Path $PSScriptRoot 'GPL-3.0.txt') $output
Copy-Item (Join-Path $PSScriptRoot 'DOTNET-LICENSE.txt') $output
Copy-Item (Join-Path $PSScriptRoot 'DOTNET-NOTICES.txt') $output
$package=Join-Path $root 'dist/K-VPN-Windows-1.14.4-x64.zip'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$stream=[IO.File]::Open($package,[IO.FileMode]::Create,[IO.FileAccess]::ReadWrite,[IO.FileShare]::None)
$zip=[IO.Compression.ZipArchive]::new($stream,[IO.Compression.ZipArchiveMode]::Create)
try {
    foreach($relative in @('K VPN.exe','engine/sing-box.exe','engine/LICENSE.txt','README.txt','THIRD-PARTY.txt','GPL-3.0.txt','DOTNET-LICENSE.txt','DOTNET-NOTICES.txt')) {
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,(Join-Path $output $relative),('K-VPN-Windows-1.14.4/'+$relative),[IO.Compression.CompressionLevel]::Optimal) | Out-Null
    }
} finally {$zip.Dispose();$stream.Dispose()}
Write-Output "Windows package: $output"
