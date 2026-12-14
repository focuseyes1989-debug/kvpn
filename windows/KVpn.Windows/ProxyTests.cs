using System.Diagnostics;
using System.IO;
using System.Text;
using System.Text.Json.Nodes;
namespace KVpn.Windows;
public static class ProxyTests {
    public static async Task Live(){
        var results=new List<string>();using var budget=new CancellationTokenSource(TimeSpan.FromMinutes(3));
        foreach(string mode in new[]{"shadowsocks","vless"}){
            var profiles=mode=="shadowsocks"?await ProxyDirectory.Outline(true,budget.Token):await ProxyDirectory.Vless("SG",true,budget.Token);bool passed=false;
            foreach(var profile in profiles.Take(3)){using var engine=new Engine();using var deadline=CancellationTokenSource.CreateLinkedTokenSource(budget.Token);deadline.CancelAfter(TimeSpan.FromSeconds(20));try{string ip=await profile.Resolve(deadline.Token);await engine.StartConfig(port=>profile.Config(port,false,ip),deadline.Token);using var client=engine.Client();string trace=await client.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",deadline.Token);string exit=trace.Split('\n').FirstOrDefault(s=>s.StartsWith("ip="))?[3..].Trim()??"";string country=trace.Split('\n').FirstOrDefault(s=>s.StartsWith("loc="))?[4..].Trim()??"";Check(GateServer.IsPublicIp(exit),"Public proxy exit required");await client.GetStringAsync("https://example.com",deadline.Token);results.Add(mode+": HTTPS verified, country="+country);passed=true;break;}catch when(!budget.IsCancellationRequested){}finally{engine.Stop();}}
            Check(passed,mode+" did not verify");
        }
        File.WriteAllLines(Path.Combine(AppContext.BaseDirectory,"proxy-live-results.txt"),results);
    }
    public const string Fixture="vless://11111111-2222-4333-8444-555555555555@server.example:443?security=reality&type=tcp&encryption=none&sni=www.example.com&pbk=jNXHt1yRo0vDuchQlIP6Z0ZvjT3KtzVI-T4E7RoLJS0&sid=0123456789abcdef&fp=chrome&flow=xtls-rprx-vision";
    static void Check(bool ok,string message){if(!ok)throw new Exception(message);}
    public static void Ui(){var owner=new MainWindow(false);using var controller=new VpnController();new System.Windows.Interop.WindowInteropHelper(owner).EnsureHandle();try{var picker=new ProtocolNetworkDialog(owner,controller);picker.Close();var vip=new VipPageWindow(owner,controller,()=>{});vip.Close();}finally{owner.AllowSessionExit();owner.Close();owner.Cleanup();}}
    public static int Run(){int count=0;var reality=ProxyProfile.Parse(Fixture);string ss="ss://"+Convert.ToBase64String(Encoding.UTF8.GetBytes("aes-128-gcm:dummy-password")).TrimEnd('=').Replace('+','-').Replace('/','_')+"@pl134.vpnbook.com:443";var outline=ProxyProfile.Parse(ss);Check(reality.Kind=="vless"&&outline.Kind=="shadowsocks","Protocol parse");count++;
        foreach(string bad in new[]{Fixture.Replace("type=tcp","type=ws"),Fixture.Replace("security=reality","security=tls"),Fixture+"&fp=firefox",Fixture.Replace("server.example","127.0.0.1"),Fixture.Replace("&sid=0123456789abcdef","&sid=a"),Fixture.Replace("pbk=jNXHt1yRo0vDuchQlIP6Z0ZvjT3KtzVI-T4E7RoLJS0","pbk=bad"),ss.Replace("pl134.vpnbook.com","other.example"),ss+"?plugin=exec"}){try{ProxyProfile.Parse(bad);throw new Exception("Invalid proxy key accepted");}catch(FormatException){count++;}}
        foreach(var p in new[]{reality,outline})foreach(bool tun in new[]{false,true})foreach(bool chained in p.Kind=="shadowsocks"?new[]{false,true}:new[]{false}){
            string config=p.Config(38273,tun,"8.8.8.8",chained?Profile.Parse(ProfileVault.Bootstrap(0)):null);var root=JsonNode.Parse(config)!;Check((string?)root["route"]!["final"]=="free-vpn"&&(string?)root["dns"]!["servers"]![0]!["detour"]=="free-vpn","No direct DNS/final bypass");if(chained)Check((string?)root["outbounds"]![0]!["detour"]=="warp","WARP transport stays beneath final proxy");count++;
            var start=new ProcessStartInfo(Engine.Binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardInput=true,RedirectStandardOutput=true,RedirectStandardError=true};start.ArgumentList.Add("check");start.ArgumentList.Add("-c");start.ArgumentList.Add("stdin");using var process=Process.Start(start)!;process.StandardInput.Write(config);process.StandardInput.Close();_ = process.StandardError.ReadToEnd();process.WaitForExit();Check(process.ExitCode==0,"Native proxy schema rejected");count++;
        }
        Check(ProxyDirectory.ParseCountries("{\"by_country\":{\"SG\":3,\"XX\":4,\"US\":0}}").SequenceEqual(new[]{"SG"}),"Country validation");count++;Check(ProxyDirectory.ParseVless(Convert.ToBase64String(Encoding.UTF8.GetBytes(Fixture+"\n"+Fixture))).Count==1,"Subscription deduplication");count++;Check(ProxyDirectory.ParseOutline(ss+" "+ss).Count==1,"Provider deduplication");count++;
        string slot="proxy-test-"+Guid.NewGuid().ToString("N");try{ProxySecrets.Save(slot,Fixture);Check(ProxySecrets.Load(slot)==Fixture,"DPAPI proxy round trip");string path=Path.Combine(ProfileVault.DirectoryPath,slot+".secret");Check(!Encoding.UTF8.GetString(File.ReadAllBytes(path)).Contains("11111111-2222"),"Proxy key encrypted");count+=2;}finally{ProxySecrets.Delete(slot);}
        count++;
        return count;
    }
}
