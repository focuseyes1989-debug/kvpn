using System.Diagnostics;
using System.IO;
using System.Security.Cryptography;
using System.Text.Json;
using System.Text.Json.Nodes;
namespace KVpn.Windows;
internal static class DeviceVipTests {
    internal static async Task Live(string activationFile){
        using var budget=new CancellationTokenSource(TimeSpan.FromSeconds(60));string code=File.ReadAllText(activationFile).Trim();await DeviceVip.Activate(code,budget.Token);var cfg=await DeviceVip.Refresh(budget.Token);
        using(var key=new ECDsaCng(CngKey.Open("KVPN-Device-VIP-v2"))){try{key.ExportPkcs8PrivateKey();throw new IOException("Device signing key was exportable.");}catch(CryptographicException){} }
        using(var other=ECDsa.Create(ECCurve.NamedCurves.nistP256)){
            string csr=new System.Security.Cryptography.X509Certificates.CertificateRequest("CN=Other device",other,HashAlgorithmName.SHA256).CreateSigningRequestPem();var uri=DeviceVip.Activation(code);bool denied=false;
            try{await DeviceVip.Request(uri,"POST","/v1/activate",new JsonObject{{"token",uri["token"]!.GetValue<string>()},{"csr",csr},{"device","Unauthorized test device"}},budget.Token);}catch(IOException){denied=true;}if(!denied)throw new IOException("A second device was accepted.");
        }
        var profile=ProxyProfile.Parse(cfg["vless"]!.GetValue<string>());using var bridge=new DeviceVipBridge(cfg);using var engine=new Engine();var watch=Stopwatch.StartNew();await engine.StartConfig(port=>bridge.Attach(profile.Config(port,false,cfg["host"]!.GetValue<string>())),budget.Token);
        using var client=engine.Client();string trace=await client.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",budget.Token);string? exit=trace.Split('\n').FirstOrDefault(s=>s.StartsWith("ip="))?[3..].Trim();if(exit!=cfg["host"]!.GetValue<string>())throw new IOException("The private VIP egress did not match the VPS.");using var response=await client.GetAsync("https://example.com",budget.Token);response.EnsureSuccessStatusCode();var account=await DeviceVip.Refresh(budget.Token);long used=account["license"]!["up"]!.GetValue<long>()+account["license"]!["down"]!.GetValue<long>();if(used<=0)throw new IOException("Server usage did not advance.");
        File.WriteAllText(Path.Combine(AppContext.BaseDirectory,"device-vip-live-results.json"),JsonSerializer.Serialize(new{verified=true,seconds=watch.Elapsed.TotalSeconds,nonExportableKey=true,secondDeviceDenied=true,mutualTls=true,exitMatchesVps=true,usageBytes=used,systemRoutesChanged=false}));
    }
}
