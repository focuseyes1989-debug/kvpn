using System.Diagnostics;
using System.IO;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;
namespace KVpn.Windows;
internal static class PsiphonTests {
    static string Fixture(string host="8.8.8.8",bool placeholder=true){string value=(placeholder?"0 0 0 0 ":host+" 0 0 0 ")+JsonSerializer.Serialize(new{ipAddress=host,sshHostKey="fixture",sshPassword="fixture",sshObfuscatedPort=9443,tlsOSSHPort=9444});return Convert.ToHexString(Encoding.UTF8.GetBytes(value));}
    internal static int Run(){int count=0;void Check(bool ok,string detail){if(!ok)throw new IOException("Psiphon: "+detail);count++;}
        foreach(bool header in new[]{false,true}){var profile=PsiphonProfile.Parse(JsonSerializer.Serialize(new{entry=Fixture(placeholder:header),name="Family",RemoteServerListURLs="ignored"}));Check(profile.Host=="8.8.8.8"&&profile.Name=="Family","Generated entry headers accepted");var config=JsonNode.Parse(profile.Config("private-data",38872))!;Check((bool)config["DisableRemoteServerListFetcher"]!&&config["RemoteServerListURLs"]==null&&config["TargetServerEntry"]!.GetValue<string>()==profile.Entry,"No public discovery or arbitrary imported settings");}
        foreach(string bad in new[]{"invalid",Fixture("127.0.0.1"),Fixture("10.0.0.1"),Fixture("192.168.1.1"),new string('a',131073)}){try{PsiphonProfile.Parse(bad);throw new Exception("Unsafe profile accepted");}catch(IOException e){Check(!e.Message.Contains("fixture"),"Invalid imports rejected without credentials");}}
        string binary=PsiphonRuntime.Ensure();var parsed=PsiphonProfile.Parse(Fixture());
        foreach(bool tun in new[]{false,true}){string config=PsiphonConfig.Build(38871,38872,tun,parsed,binary);var root=JsonNode.Parse(config)!;Check(root["endpoints"]==null&&(string?)root["route"]!["final"]=="psiphon"&&(string?)root["dns"]!["servers"]![0]!["detour"]=="psiphon","Only private SOCKS final and DNS");var rule=root["route"]!["rules"]![0]!;Check((string?)rule["process_path"]![0]==binary&&(string?)rule["ip_cidr"]![0]=="8.8.8.8/32"&&rule["port"]!.AsArray().Count==2,"Narrow process + host + port transport exception");Check((string?)root["route"]!["rules"]![3]!["action"]=="reject","Other UDP rejected");
            var info=new ProcessStartInfo(Engine.Binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardInput=true,RedirectStandardOutput=true,RedirectStandardError=true};info.ArgumentList.Add("check");info.ArgumentList.Add("-c");info.ArgumentList.Add("stdin");using var process=Process.Start(info)!;process.StandardInput.Write(config);process.StandardInput.Close();string errors=process.StandardError.ReadToEnd();process.WaitForExit();Check(process.ExitCode==0,"Engine schema rejected: "+errors);
        }Check(VpnController.SupportsMode("psiphon"),"Psiphon selectable");return count;
    }
    internal static async Task Live(string file){
        using var budget=new CancellationTokenSource(TimeSpan.FromSeconds(90));var profile=PsiphonProfile.Parse(await File.ReadAllTextAsync(file,budget.Token));using var process=new PsiphonProcess();using var engine=new Engine();int socks=TorRuntime.ReservePort();
        await process.Start(profile,socks,budget.Token);await engine.StartConfig(port=>PsiphonConfig.Build(port,socks,false,profile,PsiphonRuntime.Ensure()),budget.Token);
        using var client=engine.Client();client.Timeout=TimeSpan.FromSeconds(25);if((await client.GetStringAsync("https://api.ipify.org",budget.Token)).Trim()!=profile.Host)throw new IOException("Private exit verification failed.");await client.GetStringAsync("https://example.com/",budget.Token);
        File.WriteAllText(Path.Combine(AppContext.BaseDirectory,"psiphon-live-results.txt"),"Private Psiphon proxy and expected VPS HTTPS exit verified. No system routes or existing profiles changed.");
    }
}
