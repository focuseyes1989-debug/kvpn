using System.Diagnostics;
using System.IO;
using System.Net.Http;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Text.Json;
namespace KVpn.Windows;
internal static class LightwayTests {
    internal static int Run(){
        using var key=RSA.Create(2048);var req=new CertificateRequest("CN=Test Lightway CA",key,HashAlgorithmName.SHA256,RSASignaturePadding.Pkcs1);req.CertificateExtensions.Add(new X509BasicConstraintsExtension(true,false,0,true));using var cert=req.CreateSelfSigned(DateTimeOffset.UtcNow.AddMinutes(-1),DateTimeOffset.UtcNow.AddDays(1));
        var p=new LightwayProfile(1,"1.1.1.1",500,"udp","test.example",cert.ExportCertificatePem(),"test",new string('x',32),DateTimeOffset.UtcNow.AddHours(1).ToUnixTimeSeconds());
        LightwayProfile.Parse(JsonSerializer.Serialize(p));int count=1;
        foreach(var bad in new[]{p with{Host="127.0.0.1"},p with{Host="192.168.1.1"},p with{Port=0},p with{Transport="garbage"},p with{ExpiresAt=0},p with{Password="short"},p with{ServerName="bad\nname"}}){try{LightwayProfile.Parse(JsonSerializer.Serialize(bad));throw new Exception("Invalid Lightway profile accepted.");}catch(IOException){count++;}}
        using var config=JsonDocument.Parse(LightwayProcess.Config(p,"wintun.dll"));if(config.RootElement.GetProperty("ca_cert").GetString()!=p.CaPem||config.RootElement.GetProperty("server_dn").GetString()!=p.ServerName||config.RootElement.TryGetProperty("insecure",out _))throw new Exception("Lightway TLS configuration changed.");count++;
        if(config.RootElement.GetProperty("outside_mtu").GetInt32()!=1500)throw new Exception("Lightway transport MTU cannot carry its default 1350-byte inside frame.");count++;
        LightwayProcess.VerifyBinary();count++;return count;
    }
    internal static async Task Live(string profileFile,bool comparison=true){
        string directory=AppContext.BaseDirectory;void Progress(string text)=>File.WriteAllText(Path.Combine(directory,"lightway-test-status.txt"),text);
        var profile=LightwayProfile.Parse(File.ReadAllText(profileFile));using var total=new CancellationTokenSource(TimeSpan.FromMinutes(6));var token=total.Token;
        var results=new List<object>();string[] urls={"https://sgp-ping.vultr.com/vultr.com.100MB.bin","https://speed.cloudflare.com/__down?bytes=10000000"};
        async Task Measure(HttpClient http,string mode){http.Timeout=Timeout.InfiniteTimeSpan;foreach(var url in urls){Progress(mode+" · "+(url.Contains("vultr")?"Singapore":"Cloudflare"));using var cap=CancellationTokenSource.CreateLinkedTokenSource(token);cap.CancelAfter(TimeSpan.FromSeconds(25));long bytes=0;bool complete=false;var timer=Stopwatch.StartNew();try{using var response=await http.GetAsync(url,HttpCompletionOption.ResponseHeadersRead,cap.Token);response.EnsureSuccessStatusCode();using var stream=await response.Content.ReadAsStreamAsync(cap.Token);byte[] buffer=new byte[65536];int n;while((n=await stream.ReadAsync(buffer,cap.Token))>0)bytes+=n;complete=true;}catch(OperationCanceledException)when(!token.IsCancellationRequested){}catch(HttpRequestException){}timer.Stop();results.Add(new{mode,endpoint=url.Contains("vultr")?"Singapore":"Cloudflare",bytes,seconds=timer.Elapsed.TotalSeconds,mbps=bytes*8/timer.Elapsed.TotalSeconds/1e6,complete});File.WriteAllText(Path.Combine(directory,"lightway-speed-results.json"),JsonSerializer.Serialize(results,new JsonSerializerOptions{WriteIndented=true}));}}
        if(comparison){Progress("Checking managed VIP Windows system tunnel");
        using(var vpn=new VpnController()){
            // Selection changes are in memory only; preserve the user's saved mode.
            vpn.Preferences.FreeVpn=true;vpn.Preferences.ProxyMode="vip";
            if(!vpn.Preferences.VipTerms)throw new IOException("Review the existing Managed VIP notice before running this comparison.");
            try{await vpn.Connect();if(vpn.Status!=VpnController.State.Connected)throw new IOException("Managed VIP did not connect: "+vpn.Message);using var http=new HttpClient(new HttpClientHandler{UseProxy=false});await Measure(http,"Managed VIP system");}finally{await vpn.Disconnect();}
        }
        }
        Progress("Starting Lightway UDP handshake");
        using(var native=new LightwayProcess()){
            try{await native.Start(profile,token);Progress("Lightway verified; measuring downloads");using var http=new HttpClient(new HttpClientHandler{UseProxy=false});await Measure(http,"Lightway UDP");}
            catch{File.WriteAllText(Path.Combine(directory,"lightway-test-diagnostic.txt"),native.Diagnostic);throw;}
            finally{Progress("Stopping Lightway and restoring DNS/routes");native.Stop();}
        }
        ProxySecrets.Save("lightway-private",File.ReadAllText(profileFile));
        Progress("Completed; Lightway profile saved encrypted; previous VPN settings retained.");
    }
}
