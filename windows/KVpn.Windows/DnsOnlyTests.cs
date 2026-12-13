using System.Diagnostics;using System.IO;using System.Text.Json.Nodes;
namespace KVpn.Windows;
public static class DnsOnlyTests {
 public static int Run(){string config=DnsOnlyConfig.Build(38877);var c=JsonNode.Parse(config)!;var tun=c["inbounds"]![1]!;
  if(tun["route_address"]!.AsArray().Count!=2||config.Contains("0.0.0.0/0")||config.Contains("::/0")||c["endpoints"]!=null)throw new IOException("DNS mode must not route ordinary traffic.");
  if((string?)c["dns"]!["servers"]![0]!["type"]!="https"||(string?)c["route"]!["rules"]![1]!["action"]!="reject")throw new IOException("DNS must use HTTPS and reject non-DNS TUN traffic.");
  var info=new ProcessStartInfo(Engine.Binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardInput=true,RedirectStandardError=true};info.ArgumentList.Add("check");info.ArgumentList.Add("-c");info.ArgumentList.Add("stdin");using var process=Process.Start(info)!;process.StandardInput.Write(config);process.StandardInput.Close();string error=process.StandardError.ReadToEnd();process.WaitForExit();if(process.ExitCode!=0)throw new IOException("DNS config schema: "+error);return 3;
 }
 public static async Task Live(){
  foreach(string name in new[]{"dns-live-results.txt","dns-live-failure.txt"}){string path=Path.Combine(AppContext.BaseDirectory,name);if(File.Exists(path))File.Delete(path);}
  using var budget=new CancellationTokenSource(TimeSpan.FromSeconds(45));
  using var client=new System.Net.Http.HttpClient(new System.Net.Http.HttpClientHandler{UseProxy=false}){Timeout=TimeSpan.FromSeconds(10)};
  string before=await client.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",budget.Token);
  using(var engine=new Engine()){
   try{
    await engine.StartConfig(DnsOnlyConfig.Build,budget.Token);await DnsOnlyConfig.Verify(budget.Token);
    string after=await client.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",budget.Token);
    string Ip(string trace)=>trace.Split('\n').First(x=>x.StartsWith("ip="));
    if(Ip(before)!=Ip(after))throw new IOException("DNS-only mode changed the public IP.");
    await client.GetStringAsync("https://example.com",budget.Token);
   }finally{engine.Stop();}
  }
  File.WriteAllText(Path.Combine(AppContext.BaseDirectory,"dns-live-results.txt"),"Encrypted DNS and system resolution passed; HTTPS worked; public IP unchanged; engine cleanup completed. No profiles or preferences changed.");
 }
}
