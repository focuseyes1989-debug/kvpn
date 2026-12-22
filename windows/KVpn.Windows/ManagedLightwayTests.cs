using System.Diagnostics;
using System.IO;
using System.Net.Http;
using System.Security.Cryptography;
using System.Text.Json;
using System.Text.Json.Nodes;
namespace KVpn.Windows;
internal static class ManagedLightwayTests {
    internal static int Run(){
        var account=new JsonObject{{"license",new JsonObject{{"protocol","lightway"},{"status","active"},{"expires",DateTimeOffset.UtcNow.AddDays(1).ToUnixTimeSeconds()}}},{"lightway",new JsonObject{{"server_name","test.example"},{"ca_pem","test-ca"},{"user","test"},{"password",new string('x',32)}}}};
        var profile=ManagedLightway.NativeProfile(account,32000);if(profile.Host!="127.0.0.1"||profile.Transport!="tcp"||profile.Port!=32000)throw new Exception("Managed Lightway must use its local certificate gateway.");int count=1;
        account["license"]!["protocol"]="vless";try{ManagedLightway.NativeProfile(account,32000);throw new Exception("VLESS key accepted by Lightway.");}catch(IOException){count++;}
        account["license"]!["protocol"]="lightway";account["license"]!["status"]="quota_reached";try{ManagedLightway.NativeProfile(account,32000);throw new Exception("Exhausted key accepted by Lightway.");}catch(IOException){count++;}
        account["license"]!["status"]="active";account.Remove("lightway");try{ManagedLightway.NativeProfile(account,32000);throw new Exception("Missing backend accepted.");}catch(IOException){count++;}
        return count;
    }
    internal static async Task ManagerKey(string activationFile){
        string folder=AppContext.BaseDirectory;void Stage(string text)=>File.WriteAllText(Path.Combine(folder,"managed-lightway-manager-state.txt"),text);
        using var budget=new CancellationTokenSource(TimeSpan.FromMinutes(2));var token=budget.Token;Stage("activating Manager key");await ManagedLightway.Activate(File.ReadAllText(activationFile).Trim(),token);
        using var vpn=new VpnController();vpn.Preferences.FreeVpn=true;vpn.Preferences.ProxyMode="lightway";vpn.Preferences.LightwayTerms=true;
        try{Stage("connecting Manager key");var watch=Stopwatch.StartNew();await vpn.Connect();if(vpn.Status!=VpnController.State.Connected)throw new IOException(vpn.Message);double seconds=watch.Elapsed.TotalSeconds;
            using var http=new HttpClient(new HttpClientHandler{UseProxy=false}){Timeout=TimeSpan.FromSeconds(20)};byte[] download=await http.GetByteArrayAsync("https://speed.cloudflare.com/__down?bytes=1000000",token);if(download.Length!=1000000)throw new IOException("Managed Lightway download did not complete.");var account=await ManagedLightway.Refresh(token);long up=account["license"]!["up"]!.GetValue<long>(),down=account["license"]!["down"]!.GetValue<long>();if(down<1000000||up<=0)throw new IOException("Managed Lightway usage was not accounted.");File.WriteAllText(Path.Combine(folder,"managed-lightway-manager-results.json"),JsonSerializer.Serialize(new{verified=true,managerCreatedKey=true,connectedSeconds=seconds,downloadBytes=download.Length,up,down,protocol=account["license"]!["protocol"]!.GetValue<string>()}));Stage("connected; waiting for Manager online check");
            for(int i=0;i<60;i++){token.ThrowIfCancellationRequested();if(File.Exists(Path.Combine(folder,"managed-lightway-manager-done.txt")))break;if(!vpn.CheckAlive())throw new IOException("Managed Lightway stopped during presence test.");await Task.Delay(1000,token);}
        }finally{await vpn.Disconnect();}Stage("completed; Manager key kept active and encrypted on this PC");
    }
    internal static async Task Live(string activationFile){
        string folder=AppContext.BaseDirectory;string stateFile=Path.Combine(folder,"managed-lightway-test-state.txt");
        void Stage(string text)=>File.WriteAllText(stateFile,text);
        using var budget=new CancellationTokenSource(TimeSpan.FromMinutes(5));var token=budget.Token;
        string activation=File.ReadAllText(activationFile).Trim();Stage("activating");await ManagedLightway.Activate(activation,token);
        var cfg=ManagedLightway.Read()!;
        using(var key=new ECDsaCng(CngKey.Open("KVPN-Device-VIP-v2"))){try{key.ExportPkcs8PrivateKey();throw new IOException("Device key was exportable.");}catch(CryptographicException){}}
        using(var other=ECDsa.Create(ECCurve.NamedCurves.nistP256)){
            string csr=new System.Security.Cryptography.X509Certificates.CertificateRequest("CN=Other device",other,HashAlgorithmName.SHA256).CreateSigningRequestPem();bool denied=false;
            try{var uri=DeviceVip.Activation(activation);await DeviceVip.Request(uri,"POST","/v1/activate",new JsonObject{{"token",uri["token"]!.GetValue<string>()},{"csr",csr},{"device","Unauthorized integration test"}},token);}catch(DeviceVip.ApiException e)when(e.Status==403){denied=true;}if(!denied)throw new IOException("Second device was accepted.");
        }
        using var vpn=new VpnController();vpn.Preferences.FreeVpn=true;vpn.Preferences.ProxyMode="lightway";vpn.Preferences.LightwayTerms=true;
        try{
            Stage("connecting");var watch=Stopwatch.StartNew();await vpn.Connect();if(vpn.Status!=VpnController.State.Connected)throw new IOException(vpn.Message);double connectedSeconds=watch.Elapsed.TotalSeconds;
            Stage("connected; exhausting isolated test quota");
            using var http=new HttpClient(new HttpClientHandler{UseProxy=false}){Timeout=TimeSpan.FromSeconds(20)};long received=0;
            try{using var response=await http.GetAsync("https://speed.cloudflare.com/__down?bytes=2000000",HttpCompletionOption.ResponseHeadersRead,token);using var body=await response.Content.ReadAsStreamAsync(token);byte[] buffer=new byte[32768];int n;while((n=await body.ReadAsync(buffer,token))>0)received+=n;}catch(Exception e)when(e is HttpRequestException or IOException or OperationCanceledException){}
            for(int i=0;i<15&&vpn.Status==VpnController.State.Connected;i++){vpn.CheckAlive();await Task.Delay(500,token);}
            var account=await ManagedLightway.Refresh(token);var item=account["license"]!;long used=item["up"]!.GetValue<long>()+item["down"]!.GetValue<long>();
            if(item["status"]!.GetValue<string>()!="quota_reached"||item["quota"]==null||used>item["quota"]!.GetValue<long>()||vpn.Status==VpnController.State.Connected)throw new IOException("Live data allowance did not cut the managed Lightway tunnel.");
            File.WriteAllText(Path.Combine(folder,"managed-lightway-test-results.json"),JsonSerializer.Serialize(new{verified=true,nonExportableIdentity=true,secondDeviceDenied=true,quotaCut=true,usedBytes=used,applicationBytes=received,connectedSeconds,transport="Lightway TCP inside device mTLS"},new JsonSerializerOptions{WriteIndented=true}));
            Stage("quota-verified");
        }finally{await vpn.Disconnect();}
    }
}
