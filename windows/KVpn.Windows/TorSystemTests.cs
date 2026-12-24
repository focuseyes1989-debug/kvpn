using System.IO;
using System.Net.Http;
using System.Text.Json;
namespace KVpn.Windows;
internal static class TorSystemTests {
 internal static async Task Run(){
  string file=Path.Combine(AppContext.BaseDirectory,"tor-system-test.json"),progress=Path.Combine(AppContext.BaseDirectory,"tor-system-test.progress.txt"),settings=Path.Combine(ProfileVault.DirectoryPath,"settings.json");byte[] original=File.ReadAllBytes(settings);bool verified=false;using var vpn=new VpnController();File.WriteAllText(progress,"");
  void Report()=>File.AppendAllText(progress,DateTimeOffset.UtcNow.ToString("O")+" "+vpn.Message+Environment.NewLine);
  vpn.Changed+=Report;
  try{
   if(!vpn.Preferences.TorTerms)throw new IOException("Existing Tor consent required.");vpn.Preferences.FreeVpn=true;vpn.Preferences.ProxyMode="tor";vpn.Preferences.TorPreferWarp=true;
   await vpn.Connect().WaitAsync(TimeSpan.FromMinutes(4));if(vpn.Status!=VpnController.State.Connected)throw new IOException(vpn.Message);verified=true;
   using var client=new HttpClient(new HttpClientHandler{UseProxy=false}){Timeout=TimeSpan.FromSeconds(30)};await client.GetStringAsync("https://example.com/");
   File.WriteAllText(file,JsonSerializer.Serialize(new{verified=true,systemTunnel=true,viaWarp=vpn.TorUsesWarp,https=true}));
  }catch(Exception error){File.WriteAllText(file,JsonSerializer.Serialize(new{verified,systemTunnel=true,error=error.Message}));}
  finally{await vpn.Disconnect();vpn.Changed-=Report;File.WriteAllBytes(settings,original);}
 }
}
