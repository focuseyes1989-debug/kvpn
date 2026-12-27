using System.IO;
using System.Net;
using System.Net.Http;
using System.Net.NetworkInformation;
using System.Net.Security;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Text;
using System.Text.Json.Nodes;
using System.Text.RegularExpressions;
namespace KVpn.Windows;

/// <summary>The TLS signing key is persisted as a non-exportable Windows CNG key.</summary>
public sealed class DeviceVip {
    public sealed class ApiException(int status,string message):IOException(message){public int Status=>status;}
    const string Alias="KVPN-Device-VIP-v2";
    public static bool Exists=>ProxySecrets.Exists("device-vip");
    public static JsonObject Load(string slot="device-vip")=>JsonNode.Parse(ProxySecrets.Load(slot))!.AsObject();
    internal static void Save(JsonObject data,string slot="device-vip")=>ProxySecrets.Save(slot,data.ToJsonString());
    static ECDsaCng Identity(){
        CngKey key=CngKey.Exists(Alias)?CngKey.Open(Alias):CngKey.Create(CngAlgorithm.ECDsaP256,Alias,new CngKeyCreationParameters{ExportPolicy=CngExportPolicies.None,KeyUsage=CngKeyUsages.Signing,Provider=CngProvider.MicrosoftSoftwareKeyStorageProvider});
        return new ECDsaCng(key);
    }
    static string Csr(){using var key=Identity();return new CertificateRequest("CN=K VPN device",key,HashAlgorithmName.SHA256).CreateSigningRequestPem();}
    public static JsonObject Activation(string text){
        if(text.Length>8192||!Uri.TryCreate(text.Trim(),UriKind.Absolute,out var u)||u.Scheme!="kvip"||u.UserInfo!=""||u.Fragment!=""||u.AbsolutePath!="/"||u.Port<1||!GateServer.IsPublicIp(u.Host))throw new IOException("Import a kvip:// device activation key.");
        var q=new Dictionary<string,string>();foreach(string p in u.Query.TrimStart('?').Split('&')){var pair=p.Split('=',2);if(pair.Length!=2||!q.TryAdd(pair[0],Uri.UnescapeDataString(pair[1])))throw new IOException("Invalid activation key.");}
        if(q.Count!=2||!Regex.IsMatch(q.GetValueOrDefault("pin",""),@"\A[a-f0-9]{64}\z")||!Regex.IsMatch(q.GetValueOrDefault("token",""),@"\A[A-Za-z0-9_-]{32,128}\z"))throw new IOException("Invalid activation key.");
        return new JsonObject{{"host",u.Host},{"api_port",u.Port},{"pin",q["pin"]},{"token",q["token"]}};
    }
    static X509Certificate2 Cert(JsonObject cfg){using var key=Identity();using var leaf=X509Certificate2.CreateFromPem(cfg["certificate"]!.GetValue<string>());return leaf.CopyWithPrivateKey(key);}
    static SslClientAuthenticationOptions Options(JsonObject cfg){
        // Compatibility SNI only; the imported SPKI pin authenticates our VPS.
        var o=new SslClientAuthenticationOptions{TargetHost="www.microsoft.com",RemoteCertificateValidationCallback=(_,cert,_,_)=>{
            if(cert==null)return false;using var x=new X509Certificate2(cert);return DateTime.UtcNow>=x.NotBefore.ToUniversalTime()&&DateTime.UtcNow<=x.NotAfter.ToUniversalTime()&&Convert.ToHexString(SHA256.HashData(x.PublicKey.ExportSubjectPublicKeyInfo())).Equals(cfg["pin"]!.GetValue<string>(),StringComparison.OrdinalIgnoreCase);
        }};
        if(cfg.ContainsKey("certificate")){var leaf=Cert(cfg);var chain=new X509Certificate2Collection();chain.ImportFromPem(cfg["certificate"]!.GetValue<string>());o.ClientCertificateContext=SslStreamCertificateContext.Create(leaf,chain,offline:true);}
        return o;
    }
    internal static Socket PhysicalSocket(){
        var choices=NetworkInterface.GetAllNetworkInterfaces().Where(n=>n.OperationalStatus==OperationalStatus.Up&&n.NetworkInterfaceType is NetworkInterfaceType.Ethernet or NetworkInterfaceType.Wireless80211).Where(n=>!n.Name.Contains("KVPN",StringComparison.OrdinalIgnoreCase)&&n.GetIPProperties().GatewayAddresses.Any(g=>g.Address.AddressFamily==AddressFamily.InterNetwork&&!g.Address.Equals(IPAddress.Any))).ToList();
        var nic=choices.FirstOrDefault()??throw new IOException("No physical internet interface is available.");var props=nic.GetIPProperties();var addr=props.UnicastAddresses.First(a=>a.Address.AddressFamily==AddressFamily.InterNetwork).Address;
        var socket=new Socket(AddressFamily.InterNetwork,SocketType.Stream,ProtocolType.Tcp);try{socket.SetSocketOption(SocketOptionLevel.IP,(SocketOptionName)31 /* Windows IP_UNICAST_IF, network-byte-order interface index */,IPAddress.HostToNetworkOrder(props.GetIPv4Properties().Index));socket.Bind(new IPEndPoint(addr,0));return socket;}catch{socket.Dispose();throw;}
    }
    internal static async Task<SslStream> Socket(JsonObject cfg,int port,CancellationToken token){
        var socket=PhysicalSocket();try{await socket.ConnectAsync(cfg["host"]!.GetValue<string>(),port,token);var stream=new SslStream(new NetworkStream(socket,true),false);try{await stream.AuthenticateAsClientAsync(Options(cfg),token);return stream;}catch{stream.Dispose();throw;}}catch{socket.Dispose();throw;}
    }
    public static async Task<JsonObject> Request(JsonObject cfg,string method,string path,JsonObject? body,CancellationToken token){
        using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(TimeSpan.FromSeconds(20));
        using var handler=new SocketsHttpHandler{UseProxy=false,AllowAutoRedirect=false,SslOptions=Options(cfg),ConnectCallback=async (ctx,ct)=>{
            var s=PhysicalSocket();try{await s.ConnectAsync(ctx.DnsEndPoint,ct);return new NetworkStream(s,true);}catch{s.Dispose();throw;}
        }};
        using var client=new HttpClient(handler){MaxResponseContentBufferSize=262144};using var request=new HttpRequestMessage(new HttpMethod(method),"https://"+cfg["host"]!.GetValue<string>()+":"+cfg["api_port"]!.GetValue<int>()+path);
        // HttpClient uses Host for SNI while ConnectCallback still connects to the URI IP.
        // https://learn.microsoft.com/en-us/dotnet/core/extensions/httpclient-sni
        request.Headers.Host="www.microsoft.com";
        if(body!=null)request.Content=new StringContent(body.ToJsonString(),Encoding.UTF8,"application/json");using var response=await client.SendAsync(request,deadline.Token);string result=await response.Content.ReadAsStringAsync(deadline.Token);
        if(!response.IsSuccessStatusCode)throw new ApiException((int)response.StatusCode,result.Length<=300?result:"VIP server rejected this device.");return JsonNode.Parse(result)!.AsObject();
    }
    static void Validate(JsonObject data,JsonObject expected){
        if(data["version"]!.GetValue<int>()!=2||data["role"]!.GetValue<string>()!="client"||data["host"]!.GetValue<string>()!=expected["host"]!.GetValue<string>()||data["pin"]!.GetValue<string>()!=expected["pin"]!.GetValue<string>()||data["api_port"]!.GetValue<int>()!=expected["api_port"]!.GetValue<int>())throw new IOException("Unexpected VIP server identity.");
        using var key=Identity();using var cert=X509Certificate2.CreateFromPem(data["certificate"]!.GetValue<string>());if(!cert.PublicKey.ExportSubjectPublicKeyInfo().SequenceEqual(key.ExportSubjectPublicKeyInfo()))throw new IOException("VIP certificate belongs to another device.");
    }
    public static async Task Activate(string text,CancellationToken token,string slot="device-vip",string protocol="vless"){var cfg=Activation(text);var result=await Request(cfg,"POST","/v1/activate",new JsonObject{{"token",cfg["token"]!.GetValue<string>()},{"csr",Csr()},{"device","Windows · "+Environment.MachineName}},token);Validate(result,cfg);if((result["license"]?["protocol"]?.GetValue<string>()??"vless")!=protocol)throw new IOException("Use the matching VIP or Lightway import page for this key.");Save(result,slot);}
    public static async Task<JsonObject> Refresh(CancellationToken token,string slot="device-vip"){
        var old=Load(slot);var result=await Request(old,"GET","/v1/me",null,token);Validate(result,old);if((result["license"]?["protocol"]?.GetValue<string>()??"vless")!=(old["license"]?["protocol"]?.GetValue<string>()??"vless"))throw new IOException("VIP protocol identity changed.");using var cert=X509Certificate2.CreateFromPem(result["certificate"]!.GetValue<string>());
        if(cert.NotAfter.ToUniversalTime()-DateTime.UtcNow<TimeSpan.FromDays(14)){result=await Request(result,"POST","/v1/renew",new JsonObject{{"csr",Csr()}},token);Validate(result,old);}Save(result,slot);return result;
    }
}

/// <summary>Native VLESS uses a restricted local SOCKS detour; no private signing key enters its configuration.</summary>
public sealed class DeviceVipBridge:IDisposable {
    readonly TcpListener listener=new(IPAddress.Loopback,0);readonly CancellationTokenSource stop=new();
    readonly System.Collections.Concurrent.ConcurrentDictionary<TcpClient,byte> clients=new();readonly JsonObject cfg;
    readonly Action<string>? diagnostic;readonly int expectedPort;readonly string password=Convert.ToHexString(RandomNumberGenerator.GetBytes(24));
    public DeviceVipBridge(JsonObject config,int expectedPort=443,Action<string>? diagnostic=null){this.diagnostic=diagnostic;if(expectedPort<1||expectedPort>65535)throw new IOException("Invalid private destination");this.expectedPort=expectedPort;cfg=config;listener.Start(32);_=Accept();}
    public string ProxyUrl=>"socks5://vip:"+password+"@127.0.0.1:"+((IPEndPoint)listener.LocalEndpoint).Port;
    public string Attach(string config){var root=JsonNode.Parse(config)!;var outbounds=root["outbounds"]!.AsArray();var target=outbounds.First(n=>n?["type"]?.GetValue<string>()=="vless")!;target["detour"]="device-bridge";
        outbounds.Add(new JsonObject{{"type","socks"},{"tag","device-bridge"},{"server","127.0.0.1"},{"server_port",((IPEndPoint)listener.LocalEndpoint).Port},{"version","5"},{"username","vip"},{"password",password}});return root.ToJsonString();}
    async Task Accept(){try{while(!stop.IsCancellationRequested){var c=await listener.AcceptTcpClientAsync(stop.Token);clients[c]=0;_=Serve(c);}}catch(OperationCanceledException){}catch(SocketException)when(stop.IsCancellationRequested){} }
    static async Task<byte[]> Read(Stream s,int n,CancellationToken token){if(n<0||n>255)throw new IOException();byte[] b=new byte[n];await s.ReadExactlyAsync(b,token);return b;}
    async Task Serve(TcpClient client){int phase=1;try{using(client){using var timeout=CancellationTokenSource.CreateLinkedTokenSource(stop.Token);timeout.CancelAfter(TimeSpan.FromSeconds(20));var ct=timeout.Token;var s=client.GetStream();var head=await Read(s,2,ct);if(head[0]!=5||head[1]<1)throw new IOException();var methods=await Read(s,head[1],ct);bool auth=methods.Contains((byte)2);await s.WriteAsync(new byte[]{5,auth?(byte)2:(byte)255},ct);if(!auth){diagnostic?.Invoke("SOCKS username/password was not offered");return;}phase=2;
        if((await Read(s,1,ct))[0]!=1)throw new IOException();int len=(await Read(s,1,ct))[0];string user=Encoding.UTF8.GetString(await Read(s,len,ct));len=(await Read(s,1,ct))[0];string pass=Encoding.UTF8.GetString(await Read(s,len,ct));if(user!="vip"||!CryptographicOperations.FixedTimeEquals(Encoding.UTF8.GetBytes(pass),Encoding.ASCII.GetBytes(password)))throw new IOException();await s.WriteAsync(new byte[]{1,0},ct);
        phase=3;head=await Read(s,4,ct);if(head[0]!=5||head[1]!=1||head[2]!=0)throw new IOException();string host=head[3] switch{1=>new IPAddress(await Read(s,4,ct)).ToString(),3=>Encoding.ASCII.GetString(await Read(s,(await Read(s,1,ct))[0],ct)),_=>throw new IOException()};var p=await Read(s,2,ct);
        if(host!=cfg["host"]!.GetValue<string>()||p[0]*256+p[1]!=expectedPort)throw new IOException();phase=4;using var remote=await DeviceVip.Socket(cfg,cfg["data_port"]!.GetValue<int>(),ct);
        phase=5;await s.WriteAsync(new byte[]{5,0,0,1,127,0,0,1,0,0},ct);using var pump=CancellationTokenSource.CreateLinkedTokenSource(stop.Token);var up=s.CopyToAsync(remote,pump.Token);var down=remote.CopyToAsync(s,pump.Token);await Task.WhenAny(up,down);pump.Cancel();try{await Task.WhenAll(up,down);}catch(OperationCanceledException){}
    }}catch(Exception e)when(e is IOException or SocketException or OperationCanceledException or System.Security.Authentication.AuthenticationException){diagnostic?.Invoke("Bridge stage "+phase+" "+e.GetType().Name);}finally{clients.TryRemove(client,out _);client.Dispose();}}
    public void Dispose(){if(stop.IsCancellationRequested)return;stop.Cancel();listener.Stop();foreach(var c in clients.Keys)c.Dispose();}
}
