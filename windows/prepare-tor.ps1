$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot -Parent
$cache=Join-Path $root 'work/windows-tor'
$archive=Join-Path $cache 'verified-bundle.tar.gz'
New-Item -ItemType Directory -Force $cache | Out-Null
if(-not(Test-Path $archive)){
    $temp=Join-Path $cache 'bundle-download.tmp'
    Invoke-WebRequest 'https://dist.torproject.org/torbrowser/16.0.4/tor-expert-bundle-windows-x86_64-16.0.4.tar.gz' -OutFile $temp
    if((Get-FileHash $temp -Algorithm SHA256).Hash -ne 'A604C095282582FB7A466A47C945715F0EA148CBE8BBFE71A070970C702DBBD9'){throw 'Tor archive checksum mismatch.'}
    Move-Item -LiteralPath $temp -Destination $archive
}
if((Get-FileHash $archive -Algorithm SHA256).Hash -ne 'A604C095282582FB7A466A47C945715F0EA148CBE8BBFE71A070970C702DBBD9'){throw 'Tor archive checksum mismatch.'}
$extracted=Join-Path $cache 'extracted'
New-Item -ItemType Directory -Force $extracted | Out-Null
& tar -xf $archive -C $extracted
if($LASTEXITCODE -ne 0){throw 'Tor archive extraction failed.'}
$runtime=Join-Path $cache 'runtime'
New-Item -ItemType Directory -Force $runtime | Out-Null
# This upstream Tor executable is statically linked. No transport helpers are shipped.
Copy-Item (Join-Path $extracted 'tor/tor.exe') (Join-Path $runtime 'tor.exe') -Force
$manifest=@{'tor.exe'=(Get-FileHash (Join-Path $runtime 'tor.exe') -Algorithm SHA256).Hash}
[IO.File]::WriteAllText((Join-Path $runtime 'manifest.json'),($manifest | ConvertTo-Json),[Text.UTF8Encoding]::new($false))
$notices=Join-Path $cache 'TOR-NOTICES.txt'
$noticeText='Tor 0.4.9.18 from official expert bundle 16.0.4. Source: https://gitlab.torproject.org/tpo/core/tor . K VPN is independent of the Tor Project. Original Tor/component notices follow.'
foreach($name in @('tor','libevent','openssl','zlib')){$noticeText += [Environment]::NewLine+$name+[Environment]::NewLine+[IO.File]::ReadAllText((Join-Path $extracted "docs/$name.txt"))}
[IO.File]::WriteAllText($notices,$noticeText,[Text.UTF8Encoding]::new($false))
