using System.Diagnostics;
using System.IO;
using System.Text.Json;
using System.Text.Json.Nodes;
namespace KVpn.Windows;
public static class TorTests {
    static void Check(bool ok,string message){if(!ok)throw new IOException(message);}
    public static int Run(){
        int count=0;string binary=TorRuntime.Ensure();
        var info=new ProcessStartInfo(binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,RedirectStandardError=true};info.ArgumentList.Add("--version");using(var p=Process.Start(info)!){string output=p.StandardOutput.ReadToEnd();p.WaitForExit();Check(p.ExitCode==0&&output.Contains("Tor version "+TorRuntime.Version),"Pinned Tor runtime version");count++;}
        foreach(bool tun in new[]{false,true})foreach(bool warp in new[]{false,true}){
            string config=TorConfig.Build(38871,38872,38873,"test-random-local-password",tun,warp?Profile.Parse(ProfileVault.Bootstrap(0)):null);var root=JsonNode.Parse(config)!;
            Check((string?)root["route"]!["final"]=="tor"&&(string?)root["dns"]!["servers"]![0]!["detour"]=="tor","Tor DNS/final route");count++;
            Check((string?)root["route"]!["rules"]![0]!["inbound"]![0]=="tor-relay"&&(string?)root["route"]!["rules"]![0]!["outbound"]==(warp?"warp":"tor-direct"),"Only authenticated relay inbound may use transport");count++;
            Check((string?)root["route"]!["rules"]![3]!["action"]=="reject"&&(string?)root["route"]!["rules"]![3]!["network"]=="udp","UDP fail closed");count++;
            var start=new ProcessStartInfo(Engine.Binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardInput=true,RedirectStandardOutput=true,RedirectStandardError=true};start.ArgumentList.Add("check");start.ArgumentList.Add("-c");start.ArgumentList.Add("stdin");using var process=Process.Start(start)!;process.StandardInput.Write(config);process.StandardInput.Close();string error=process.StandardError.ReadToEnd();process.WaitForExit();Check(process.ExitCode==0,"Tor engine schema rejected: "+error);count++;
        }
        var saved=Profile.Parse(ProfileVault.Bootstrap(0)) with{Endpoint="188.114.98.205:4500"};var seen=new List<string>();
        var chosen=TorTransportPolicy.Select(saved,(candidate,ct)=>{seen.Add(candidate.Endpoint);return Task.FromResult(seen.Count==2);},_=>{},CancellationToken.None).GetAwaiter().GetResult();
        Check(seen[0]=="188.114.98.205:500"&&chosen?.Endpoint=="188.114.99.1:500","Tor retries verified port-500 routes");count++;
        Check(chosen!.PrivateKey==saved.PrivateKey&&chosen.PublicKey==saved.PublicKey&&saved.Endpoint=="188.114.98.205:4500","Tor transport keeps identity and saved endpoint");count++;
        Check(TorTransportPolicy.Candidates(saved.Endpoint).Last()==saved.Endpoint,"Tor preserves saved fallback port");count++;
        using var cancel=new CancellationTokenSource();cancel.Cancel();try{TorTransportPolicy.Select(saved,(_,ct)=>Task.FromResult(true),_=>{},cancel.Token).GetAwaiter().GetResult();throw new IOException("Tor swallowed cancellation");}catch(OperationCanceledException){count++;}
        return count;
    }
    public static async Task Live(){
        using var budget=new CancellationTokenSource(TimeSpan.FromMinutes(3));using var engine=new Engine();using var tor=new TorProcess();int socks=TorRuntime.ReservePort(),relay=TorRuntime.ReservePort();while(relay==socks)relay=TorRuntime.ReservePort();string password=Guid.NewGuid().ToString("N");
        await engine.StartConfig(port=>TorConfig.Build(port,socks,relay,password,false,null),budget.Token);
        await tor.Start(socks,relay,password,_=>{},budget.Token);await tor.Wait(TimeSpan.FromSeconds(120),budget.Token);
        using var client=engine.Client();client.Timeout=TimeSpan.FromSeconds(25);using var json=JsonDocument.Parse(await client.GetStringAsync("https://check.torproject.org/api/ip",budget.Token));Check(json.RootElement.GetProperty("IsTor").GetBoolean(),"Tor exit must be verified");await client.GetStringAsync("https://example.com/",budget.Token);
        File.WriteAllText(Path.Combine(AppContext.BaseDirectory,"tor-live-results.txt"),"Official Tor checker verified exit and independent HTTPS succeeded. Isolated proxy only; no Windows system routes or user preferences changed.");
    }
}
