using System.Diagnostics;
using System.IO;
using System.Text.Json;
namespace KVpn.Windows;
internal static class VipTests {
    internal static int Run(){
        using var controller=new VpnController();
        controller.Preferences.FreeVpn=true;controller.Preferences.ProxyMode="vip";
        if(controller.Mode!="vip")throw new Exception("VIP mode was not retained.");
        controller.Preferences.ProxyMode="vless-public";
        if(controller.Mode!="vless-public")throw new Exception("Public VLESS mode was changed.");
        string slot="vip-self-test-"+Guid.NewGuid().ToString("N");
        try{ProxySecrets.Save(slot,"private-vip-fixture");if(ProxySecrets.Load(slot)!="private-vip-fixture")throw new Exception("VIP encrypted storage failed.");}
        finally{ProxySecrets.Delete(slot);}
        return 3;
    }
    internal static async Task Live(string keyFile){
        using var budget=new CancellationTokenSource(TimeSpan.FromSeconds(25));
        var profile=ProxyProfile.Parse(File.ReadAllText(keyFile).Trim());
        if(profile.Kind!="vless")throw new IOException("A VLESS VIP key is required.");
        string ip=await profile.Resolve(budget.Token);
        using var engine=new Engine();var elapsed=Stopwatch.StartNew();
        try{
            await engine.StartConfig(port=>profile.Config(port,false,ip),budget.Token);
            using var client=engine.Client();
            string trace=await client.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",budget.Token);
            string? exit=trace.Split('\n').FirstOrDefault(x=>x.StartsWith("ip="))?[3..].Trim();
            if(exit!=ip)throw new IOException("VIP server egress did not match the selected VPS.");
            using var response=await client.GetAsync("https://example.com/",budget.Token);response.EnsureSuccessStatusCode();
            File.WriteAllText(Path.Combine(AppContext.BaseDirectory,"vip-live-results.json"),JsonSerializer.Serialize(new{verified=true,seconds=elapsed.Elapsed.TotalSeconds,server=ip,exitMatchesServer=true,https=(int)response.StatusCode,systemRoutesChanged=false}));
        }finally{engine.Stop();}
    }
}
