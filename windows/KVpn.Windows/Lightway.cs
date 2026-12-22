using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Runtime.InteropServices;
using System.Security.AccessControl;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Security.Principal;
using System.Text.Json;
namespace KVpn.Windows;

public sealed record LightwayProfile(int Version,string Host,int Port,string Transport,string ServerName,string CaPem,string User,string Password,long ExpiresAt) {
    internal static readonly JsonSerializerOptions Json=new(){PropertyNameCaseInsensitive=true};
    public static LightwayProfile Parse(string text){
        if(text.Length>20000)throw new IOException("Lightway profile is too large.");
        var p=JsonSerializer.Deserialize<LightwayProfile>(text,Json)??throw new IOException("Invalid Lightway profile.");
        if(p.Version!=1||!IPAddress.TryParse(p.Host,out var address)||address.AddressFamily!=System.Net.Sockets.AddressFamily.InterNetwork||!GateServer.IsPublicIp(p.Host)||p.Port<1||p.Port>65535||p.Transport is not ("udp" or "tcp"))throw new IOException("Use a public IPv4 Lightway server and UDP/TCP transport.");
        if(string.IsNullOrWhiteSpace(p.ServerName)||p.ServerName.Length>253||p.ServerName.Any(c=>!char.IsAsciiLetterOrDigit(c)&&c!='.'&&c!='-')||string.IsNullOrWhiteSpace(p.User)||p.User.Length>128||p.Password==null||p.Password.Length<16||p.Password.Length>512)throw new IOException("Invalid Lightway identity.");
        if(p.ExpiresAt<=DateTimeOffset.UtcNow.ToUnixTimeSeconds())throw new IOException("Lightway test access has expired. Request a new test profile.");
        using var ca=X509Certificate2.CreateFromPem(p.CaPem);if(!ca.Extensions.OfType<X509BasicConstraintsExtension>().Any(e=>e.CertificateAuthority)||ca.NotAfter.ToUniversalTime()<=DateTime.UtcNow)throw new IOException("Lightway CA is invalid or expired.");
        return p;
    }
}

internal sealed class LightwayProcess:IDisposable {
    internal const string Hash="8EAF368781B6C3999026A7513054896ED36DA4C5F1352B797B20415212A341CF";
    internal static string RuntimeDirectory=>Path.Combine(ProfileVault.DirectoryPath,"lightway-engine-"+Hash[..12]);
    internal static string Binary=>Path.Combine(RuntimeDirectory,"client.exe");
    Process? process;IntPtr job;string? directory;bool online,managedNetwork;string lastError="";
    public bool Alive=>process is {HasExited:false};
    public bool Online=>online&&Alive;
    internal string Diagnostic=>lastError;
    internal static bool HasIpv6Gateway()=>System.Net.NetworkInformation.NetworkInterface.GetAllNetworkInterfaces().Any(n=>n.OperationalStatus==System.Net.NetworkInformation.OperationalStatus.Up&&n.NetworkInterfaceType is System.Net.NetworkInformation.NetworkInterfaceType.Ethernet or System.Net.NetworkInformation.NetworkInterfaceType.Wireless80211&&n.GetIPProperties().GatewayAddresses.Any(g=>g.Address.AddressFamily==System.Net.Sockets.AddressFamily.InterNetworkV6&&!g.Address.Equals(IPAddress.IPv6Any)));
    internal static void VerifyBinary(){
        Directory.CreateDirectory(RuntimeDirectory);
        foreach(var (name,hash) in new[]{("client.exe",Hash),("wintun.dll","E5DA8447DC2C320EDC0FC52FA01885C103DE8C118481F683643CACC3220DAFCE"),("LICENSE.txt",""),("WINTUN-LICENSE.txt","")}){
            string path=Path.Combine(RuntimeDirectory,name);
            if(!File.Exists(path)){using var resource=typeof(LightwayProcess).Assembly.GetManifestResourceStream("LightwayRuntime."+name)??throw new IOException("Lightway runtime is missing.");string temporary=path+Guid.NewGuid().ToString("N")+".tmp";try{using(var output=File.Create(temporary))resource.CopyTo(output);File.Move(temporary,path,true);}finally{if(File.Exists(temporary))File.Delete(temporary);}}
            if(hash.Length>0){using var file=File.OpenRead(path);if(Convert.ToHexString(SHA256.HashData(file))!=hash)throw new IOException("Lightway runtime checksum does not match. Download K VPN again.");}
        }
    }
    internal static string Config(LightwayProfile p,string wintun)=>JsonSerializer.Serialize(new{server=p.Host+":"+p.Port,mode=p.Transport,server_dn=p.ServerName,ca_cert=p.CaPem,user=p.User,password=p.Password,tun_name="KVPN-Lightway",device_guid="b78f5014-d2cb-4eb5-a63c-753c4c2ec301",wintun_file=wintun,tun_local_ip="100.64.0.6",tun_peer_ip="100.64.0.5",tun_dns_ip="1.1.1.1",outside_mtu=1500,route_mode="default",dns_config_mode="default",log_level="debug",keepalive_interval="10s",keepalive_timeout="30s",keepalive_continuous=true,keyshare=(string?)null,enable_pmtud=true,enable_expresslane=false});
    public async Task Start(LightwayProfile p,CancellationToken token,string? expectedExit=null){
        Stop();if(HasIpv6Gateway())throw new IOException("This Lightway prototype supports IPv4-only networks. Use Managed VIP on a network with native IPv6.");VerifyBinary();directory=Path.Combine(ProfileVault.DirectoryPath,"lightway-runtime-"+Guid.NewGuid().ToString("N"));
        var access=new DirectorySecurity();access.SetAccessRuleProtection(true,false);access.AddAccessRule(new FileSystemAccessRule(WindowsIdentity.GetCurrent().User!,FileSystemRights.FullControl,InheritanceFlags.ContainerInherit|InheritanceFlags.ObjectInherit,PropagationFlags.None,AccessControlType.Allow));new DirectoryInfo(directory).Create(access);
        string config=Path.Combine(directory,"client.json");var native=System.Text.Json.Nodes.JsonNode.Parse(Config(p,Path.Combine(RuntimeDirectory,"wintun.dll")))!;
        if(expectedExit!=null){if(p.Host!="127.0.0.1"||p.Transport!="tcp")throw new IOException("Invalid managed Lightway relay.");native["route_mode"]="noexec";}
        File.WriteAllText(config,native.ToJsonString());
        var info=new ProcessStartInfo(Binary){UseShellExecute=false,CreateNoWindow=false,WindowStyle=ProcessWindowStyle.Hidden,RedirectStandardOutput=true,RedirectStandardError=true,WorkingDirectory=Path.GetDirectoryName(Binary)!};info.ArgumentList.Add("-c");info.ArgumentList.Add(config);
        process=Process.Start(info)??throw new IOException("Lightway could not start.");job=Job.Create(process);
        void Observe(string? line){if(line==null)return;if(line.Contains("State changed to",StringComparison.OrdinalIgnoreCase))online=line.Contains("Online",StringComparison.Ordinal);if(line.Contains("ERROR",StringComparison.Ordinal)||line.Contains("WARN",StringComparison.Ordinal)||line.StartsWith("Error:",StringComparison.Ordinal)||lastError.Length>0&&!System.Text.RegularExpressions.Regex.IsMatch(line,@"^\d{4}-\d{2}-\d{2}T")){lastError+="\n"+line.Replace(p.Password,"[redacted]");if(lastError.Length>3500)lastError=lastError[^3500..];}}
        process.OutputDataReceived+=(_,e)=>Observe(e.Data);process.ErrorDataReceived+=(_,e)=>Observe(e.Data);process.BeginOutputReadLine();process.BeginErrorReadLine();
        using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(TimeSpan.FromSeconds(45));
        using var http=new HttpClient(new HttpClientHandler{UseProxy=false}){Timeout=TimeSpan.FromSeconds(5)};
        while(!deadline.IsCancellationRequested){
            if(!Alive)throw new IOException("Lightway stopped during setup. Check the profile, certificate, packet size and administrator access.");
            // A matching HTTPS egress is required in addition to native Online; the
            // native state prevents another VPN on the same VPS from passing this check.
            if(Online&&expectedExit!=null&&!managedNetwork){managedNetwork=true;await ConfigureManagedRoutes();}
            if(Online)try{string trace=await http.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",deadline.Token);if(trace.Split('\n').Any(l=>l.Trim()=="ip="+(expectedExit??p.Host))){await http.GetStringAsync("https://example.com/",deadline.Token);return;}}catch(HttpRequestException){}catch(OperationCanceledException)when(!deadline.IsCancellationRequested){}
            await Task.Delay(500,deadline.Token);
        }
        throw new IOException("Lightway handshake or verified internet access timed out.");
    }
    [DllImport("kernel32.dll",SetLastError=true)]static extern bool AttachConsole(uint pid);
    [DllImport("kernel32.dll")]static extern bool FreeConsole();
    [DllImport("kernel32.dll")]static extern bool SetConsoleCtrlHandler(IntPtr handler,bool add);
    [DllImport("kernel32.dll")]static extern bool GenerateConsoleCtrlEvent(uint signal,uint group);
    static async Task NetworkCommand(string command){var info=new ProcessStartInfo("powershell.exe"){UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,RedirectStandardError=true};info.ArgumentList.Add("-NoProfile");info.ArgumentList.Add("-NonInteractive");info.ArgumentList.Add("-Command");info.ArgumentList.Add(command);using var p=Process.Start(info)??throw new IOException("Could not configure the Lightway interface.");var output=p.StandardOutput.ReadToEndAsync();var errors=p.StandardError.ReadToEndAsync();using var deadline=new CancellationTokenSource(TimeSpan.FromSeconds(20));try{await p.WaitForExitAsync(deadline.Token).ConfigureAwait(false);}catch{try{p.Kill(true);}catch{}throw new IOException("Lightway route operation timed out.");}await output.ConfigureAwait(false);await errors.ConfigureAwait(false);if(p.ExitCode!=0)throw new IOException("Could not configure the Lightway interface routes.");}
    static Task ConfigureManagedRoutes()=>NetworkCommand("$ErrorActionPreference='Stop'; $taskIf=(Get-NetAdapter -Name 'KVPN-Lightway').ifIndex; $taskIp=Get-NetIPAddress -InterfaceIndex $taskIf -AddressFamily IPv4 -ErrorAction SilentlyContinue | Where-Object IPAddress -eq '100.64.0.6'; if($taskIp){$taskIp | Set-NetIPAddress -PrefixLength 30 -ErrorAction Stop}else{New-NetIPAddress -InterfaceIndex $taskIf -IPAddress '100.64.0.6' -PrefixLength 30 -PolicyStore ActiveStore | Out-Null}; foreach($taskPrefix in @('0.0.0.0/1','128.0.0.0/1')){if(-not(Get-NetRoute -InterfaceIndex $taskIf -DestinationPrefix $taskPrefix -ErrorAction SilentlyContinue)){New-NetRoute -InterfaceIndex $taskIf -DestinationPrefix $taskPrefix -NextHop '100.64.0.5' -RouteMetric 10 -PolicyStore ActiveStore | Out-Null}}");
    static Task ClearManagedRoutes()=>NetworkCommand("$ErrorActionPreference='Stop'; $taskAdapter=Get-NetAdapter -Name 'KVPN-Lightway' -ErrorAction SilentlyContinue; if($taskAdapter){Get-NetRoute -InterfaceIndex $taskAdapter.ifIndex -AddressFamily IPv4 -ErrorAction SilentlyContinue | Where-Object {$_.DestinationPrefix -in @('0.0.0.0/1','128.0.0.0/1')} | Remove-NetRoute -Confirm:$false -ErrorAction SilentlyContinue}");
    public void Stop(){
        if(managedNetwork){try{ClearManagedRoutes().GetAwaiter().GetResult();}catch(IOException){}managedNetwork=false;}
        if(process!=null){try{if(!process.HasExited){if(AttachConsole((uint)process.Id)){SetConsoleCtrlHandler(IntPtr.Zero,true);try{GenerateConsoleCtrlEvent(0,0);process.WaitForExit(6000);}finally{FreeConsole();SetConsoleCtrlHandler(IntPtr.Zero,false);}}if(!process.HasExited){process.Kill(true);process.WaitForExit(3000);CleanupDns();}}}catch(InvalidOperationException){}finally{process.Dispose();process=null;}}
        if(job!=IntPtr.Zero){Job.CloseHandle(job);job=IntPtr.Zero;}online=false;
        if(directory!=null){try{File.Delete(Path.Combine(directory,"client.json"));Directory.Delete(directory);}catch(IOException){}directory=null;}
    }
    static void CleanupDns(){var info=new ProcessStartInfo("powershell.exe"){UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,RedirectStandardError=true};info.ArgumentList.Add("-NoProfile");info.ArgumentList.Add("-Command");info.ArgumentList.Add("Get-DnsClientNrptRule | Where-Object -Property Comment -eq 'lightway-dns' | Remove-DnsClientNrptRule -Force");using var p=Process.Start(info);p?.WaitForExit(5000);}
    public void Dispose()=>Stop();
}
