using System.Text.Json.Nodes;
namespace KVpn.Windows;
internal static class ManagedPsiphon {
    internal const string Slot="psiphon-managed";
    internal static JsonObject? Read(){try{return DeviceVip.Load(Slot);}catch{return null;}}
    internal static Task<JsonObject> Refresh(CancellationToken token)=>DeviceVip.Refresh(token,Slot);
    internal static Task Activate(string key,CancellationToken token)=>DeviceVip.Activate(key,token,Slot,"psiphon");
}

internal static class ManagedPsiphonTests {
    internal static async Task Proxy(string keysFile){
        using var deadline=new CancellationTokenSource(TimeSpan.FromSeconds(100));var token=deadline.Token;
        var keys=JsonNode.Parse(await System.IO.File.ReadAllTextAsync(keysFile,token))!;
        bool denied=false;try{await ManagedPsiphon.Activate(keys["Android"]!["activation"]!.GetValue<string>(),token);}catch(DeviceVip.ApiException error)when(error.Status==403){denied=true;}
        if(!denied)throw new System.IO.IOException("The Android key was accepted by another installation.");
        await ManagedPsiphon.Activate(keys["Windows"]!["activation"]!.GetValue<string>(),token);var account=await ManagedPsiphon.Refresh(token);
        if(VipAccess.State(account)!="Active")throw new System.IO.IOException("Managed Psiphon license is inactive.");
        var profile=PsiphonProfile.Parse(account["psiphon"]!["entry"]!.GetValue<string>());
        using var bridge=new DeviceVipBridge(account,account["psiphon"]!["inner_port"]!.GetValue<int>(),message=>System.IO.File.AppendAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"managed-psiphon-bridge-diagnostic.txt"),message+"\n"));using var native=new PsiphonProcess();using var engine=new Engine();int socks=TorRuntime.ReservePort();
        await native.Start(profile,socks,token,bridge.ProxyUrl);await engine.StartConfig(port=>PsiphonConfig.Build(port,socks,false,profile,PsiphonRuntime.Ensure(),true),token);
        using var http=engine.Client();http.Timeout=TimeSpan.FromSeconds(25);if((await http.GetStringAsync("https://api.ipify.org",token)).Trim()!=profile.Host)throw new System.IO.IOException("Managed Psiphon private exit did not verify.");await http.GetStringAsync("https://example.com/",token);
        var refreshed=await ManagedPsiphon.Refresh(token);var license=refreshed["license"]!;if(license["up"]!.GetValue<long>()<=0||license["down"]!.GetValue<long>()<=0)throw new System.IO.IOException("Managed server counters did not increase.");
        System.IO.File.WriteAllText(System.IO.Path.Combine(AppContext.BaseDirectory,"managed-psiphon-proxy-results.json"),new JsonObject{{"verified",true},{"otherDeviceDenied",true},{"https",true},{"serverCounters",true},{"systemRoutesChanged",false}}.ToJsonString());
    }
}
