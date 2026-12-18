using System.Globalization;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Text.RegularExpressions;
namespace KVpn.Windows;

public sealed record ProxyProfile(string Kind,string Host,int Port,string Original,Dictionary<string,string> Options) {
    static string Decode(string s)=>Uri.UnescapeDataString(s.Replace("+"," "));
    public static string Decode64(string s)=>Encoding.UTF8.GetString(Convert.FromBase64String(s.Replace('-','+').Replace('_','/').PadRight((s.Length+3)/4*4,'=')));
    public static string SsCountry(string host)=>host is "pl134.vpnbook.com" or "pl140.vpnbook.com"?"PL":host=="ca225.vpnbook.com"?"CA":"";
    public static ProxyProfile Parse(string key,bool personalOutline=false){
        try{
            if(key.Length>8192||key!=key.Trim()||key.Any(char.IsControl))throw new FormatException();var u=new Uri(key,UriKind.Absolute);if(u.Port<1||u.Port>65535||u.AbsolutePath is not ("" or "/"))throw new FormatException();
            if(IPAddress.TryParse(u.Host,out _)&&!GateServer.IsPublicIp(u.Host)||Uri.CheckHostName(u.Host)==UriHostNameType.Unknown)throw new FormatException();
            var q=new Dictionary<string,string>();foreach(var pair in u.Query.TrimStart('?').Split('&',StringSplitOptions.RemoveEmptyEntries)){var parts=pair.Split('=',2);if(parts.Length!=2||!q.TryAdd(Decode(parts[0]),Decode(parts[1]))||Decode(parts[1]).Any(char.IsControl))throw new FormatException();}
            if(u.Scheme=="trojan"&&personalOutline){
                if(q.Keys.Except(new[]{"sni","security","type"}).Any()||q.GetValueOrDefault("security","tls")!="tls"||q.GetValueOrDefault("type","tcp")!="tcp")throw new FormatException();
                string secret=Uri.UnescapeDataString(u.UserInfo),sni=q.GetValueOrDefault("sni",u.Host);
                if(secret.Length is <1 or >512||secret.Any(char.IsControl)||(Uri.CheckHostName(sni)!=UriHostNameType.Dns&&!(IPAddress.TryParse(sni,out _)&&GateServer.IsPublicIp(sni)))||!sni.Contains('.'))throw new FormatException();
                return new("trojan",u.Host,u.Port,key,new(){{"password",secret},{"sni",sni}});
            }
            if(u.Scheme=="ss"){
                if(!personalOutline&&SsCountry(u.Host)==""||q.Keys.Any(k=>k!="outline")||q.TryGetValue("outline",out var o)&&o!="1")throw new FormatException();var auth=Decode64(u.UserInfo).Split(':',2);
                if(auth.Length!=2||auth[0] is not ("aes-128-gcm" or "aes-256-gcm" or "chacha20-ietf-poly1305")||auth[1].Length is <1 or >256||auth[1].Any(char.IsControl))throw new FormatException();return new("shadowsocks",u.Host,u.Port,key,new(){{"method",auth[0]},{"password",auth[1]}});
            }
            if(u.Scheme!="vless"||!Regex.IsMatch(u.UserInfo,@"\A[a-fA-F0-9]{8}(-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}\z")||q.Keys.Except(new[]{"security","type","encryption","flow","sni","pbk","sid","fp","spx"}).Any())throw new FormatException();
            string Get(string k,string d="")=>q.GetValueOrDefault(k,d);
            if(Get("security")!="reality"||Get("type","tcp")!="tcp"||Get("encryption","none")!="none"||Get("flow") is not ("" or "xtls-rprx-vision")||Uri.CheckHostName(Get("sni"))!=UriHostNameType.Dns||!Get("sni").Contains('.')||!Regex.IsMatch(Get("pbk"),@"\A[A-Za-z0-9_-]{43}\z")||Convert.FromBase64String(Get("pbk").Replace('-','+').Replace('_','/')+"=").Length!=32||!Regex.IsMatch(Get("sid"),@"\A(?:[a-fA-F0-9]{2}){0,8}\z")||Get("fp","chrome") is not ("chrome" or "firefox" or "safari" or "edge"))throw new FormatException();q["uuid"]=u.UserInfo;return new("vless",u.Host,u.Port,key,q);
        }catch(Exception e)when(e is UriFormatException or FormatException or ArgumentException){throw new FormatException("Use a supported VPNBook ss:// key or VLESS REALITY TCP key (optional Vision). Unsupported transports/options are rejected.");}
    }
    public string Config(int port,bool tun,string ip,Profile? transport=null){
        if(!GateServer.IsPublicIp(ip))throw new IOException("No public server address.");var root=JsonNode.Parse(Profile.Parse(ProfileVault.Bootstrap(0)).EngineConfig(port,tun))!;root["log"]=new JsonObject{{"level","warn"}};root.AsObject().Remove("endpoints");root["route"]!["auto_detect_interface"]=tun;root["route"]!["final"]="free-vpn";root["dns"]!["servers"]![0]!["detour"]="free-vpn";root["dns"]!["strategy"]="ipv4_only";
        var outbound=new JsonObject{{"type",Kind},{"tag","free-vpn"},{"server",ip},{"server_port",Port}};
        if(Kind=="shadowsocks"){outbound["method"]=Options["method"];outbound["password"]=Options["password"];}
        else if(Kind=="trojan"){outbound["password"]=Options["password"];outbound["tls"]=new JsonObject{{"enabled",true},{"server_name",Options["sni"]}};}
        else{outbound["uuid"]=Options["uuid"];outbound["packet_encoding"]="xudp";if(Options.GetValueOrDefault("flow","")!="")outbound["flow"]=Options["flow"];outbound["tls"]=new JsonObject{{"enabled",true},{"server_name",Options["sni"]},{"utls",new JsonObject{{"enabled",true},{"fingerprint",Options.GetValueOrDefault("fp","chrome")}}},{"reality",new JsonObject{{"enabled",true},{"public_key",Options["pbk"]},{"short_id",Options.GetValueOrDefault("sid","")}}}};}
        if(transport!=null){root["endpoints"]=JsonNode.Parse(transport.EngineConfig(port,false))!["endpoints"]!.DeepClone();outbound["detour"]="warp";}
        root["outbounds"]=new JsonArray(outbound);return root.ToJsonString();
    }
    public async Task<string> Resolve(CancellationToken token){var addresses=await Dns.GetHostAddressesAsync(Host,token);return addresses.FirstOrDefault(a=>a.AddressFamily==AddressFamily.InterNetwork&&GateServer.IsPublicIp(a.ToString()))?.ToString()??throw new IOException("No public IPv4 server address.");}
}

public static class ProxySecrets {
    static string PathFor(string slot){if(!Regex.IsMatch(slot,@"\A[a-z0-9_-]+\z"))throw new ArgumentException();return Path.Combine(ProfileVault.DirectoryPath,slot+".secret");}
    public static bool Exists(string slot)=>File.Exists(PathFor(slot));
    public static string Load(string slot)=>Encoding.UTF8.GetString(ProtectedData.Unprotect(File.ReadAllBytes(PathFor(slot)),null,DataProtectionScope.CurrentUser));
    public static void Save(string slot,string text){Directory.CreateDirectory(ProfileVault.DirectoryPath);string path=PathFor(slot),temp=path+Guid.NewGuid().ToString("N")+".tmp";try{File.WriteAllBytes(temp,ProtectedData.Protect(Encoding.UTF8.GetBytes(text),null,DataProtectionScope.CurrentUser));File.Move(temp,path,true);}finally{if(File.Exists(temp))File.Delete(temp);}}
    public static void Delete(string slot){if(Exists(slot))File.Delete(PathFor(slot));}
}

public static class ProxyDirectory {
    public const string Source="https://github.com/Au1rxx/free-vpn-subscriptions";
    const string Base="https://raw.githubusercontent.com/Au1rxx/free-vpn-subscriptions/main/output/";
    static readonly HttpClient http=new(new HttpClientHandler{UseProxy=false,AllowAutoRedirect=false}){Timeout=TimeSpan.FromSeconds(20)};
    static readonly HashSet<string> Iso=CultureInfo.GetCultures(CultureTypes.SpecificCultures).Select(c=>new RegionInfo(c.Name).TwoLetterISORegionName).ToHashSet();
    public static bool Country(string code)=>Regex.IsMatch(code,@"\A[A-Z]{2}\z")&&Iso.Contains(code);
    static async Task<string> Fetch(string url,int limit,CancellationToken token){using var response=await http.GetAsync(url,HttpCompletionOption.ResponseHeadersRead,token);response.EnsureSuccessStatusCode();using var input=await response.Content.ReadAsStreamAsync(token);using var output=new MemoryStream();byte[] buffer=new byte[8192];int n;while((n=await input.ReadAsync(buffer,token))>0){if(output.Length+n>limit)throw new IOException("Directory too large.");output.Write(buffer,0,n);}return Encoding.UTF8.GetString(output.ToArray());}
    static string Cached(string slot,TimeSpan age){using var d=JsonDocument.Parse(ProxySecrets.Load(slot));long elapsed=DateTimeOffset.UtcNow.ToUnixTimeSeconds()-d.RootElement.GetProperty("time").GetInt64();if(elapsed<0||elapsed>age.TotalSeconds)throw new IOException();return d.RootElement.GetProperty("data").GetString()!;}
    static async Task<T> Load<T>(string slot,bool refresh,Func<string,T> parse,Func<Task<string>> fetch,CancellationToken token){if(!refresh)try{return parse(Cached(slot,TimeSpan.FromMinutes(15)));}catch{}try{string text=await fetch();var result=parse(text);ProxySecrets.Save(slot,JsonSerializer.Serialize(new{time=DateTimeOffset.UtcNow.ToUnixTimeSeconds(),data=text}));return result;}catch when(!token.IsCancellationRequested){try{return parse(Cached(slot,TimeSpan.FromHours(24)));}catch{throw new IOException("Directory unavailable. Refresh through a working connection or import a key.");}}}
    public static List<string> ParseCountries(string text){if(text.Length>256*1024)throw new FormatException();using var d=JsonDocument.Parse(text);var result=d.RootElement.GetProperty("by_country").EnumerateObject().Where(p=>Country(p.Name)&&p.Value.TryGetInt32(out int n)&&n>0).Select(p=>p.Name).OrderBy(c=>new RegionInfo(c).EnglishName).ToList();if(result.Count==0)throw new FormatException();return result;}
    public static List<ProxyProfile> ParseVless(string text){if(text.Length>4*1024*1024)throw new FormatException();if(!text.Contains("://"))text=ProxyProfile.Decode64(text.Trim());var result=new List<ProxyProfile>();var seen=new HashSet<string>();int size=0;foreach(string line in text.Split('\n')){try{var p=ProxyProfile.Parse(line.Trim().Split('#')[0]);if(p.Kind!="vless"||!seen.Add(p.Host+":"+p.Port+":"+p.Options["uuid"]))continue;size+=Encoding.UTF8.GetByteCount(p.Original);if(size>100000)break;result.Add(p);}catch(FormatException){}if(result.Count==20)break;}if(result.Count==0)throw new FormatException("No compatible REALITY TCP servers.");return result;}
    public static List<ProxyProfile> ParseOutline(string html){if(html.Length>1024*1024)throw new FormatException();var result=new List<ProxyProfile>();foreach(Match m in Regex.Matches(html,"ss://[^\\s\"'<>\\\\]+")){try{var p=ProxyProfile.Parse(WebUtility.HtmlDecode(m.Value));if(p.Kind=="shadowsocks"&&!result.Any(x=>x.Host==p.Host))result.Add(p);}catch(FormatException){}}if(result.Count==0)throw new FormatException();return result;}
    public static Task<List<string>> Countries(bool refresh,CancellationToken token)=>Load("vless-countries",refresh,ParseCountries,()=>Fetch(Base+"status.json",256*1024,token),token);
    public static Task<List<ProxyProfile>> Vless(string code,bool refresh,CancellationToken token){if(!Country(code))throw new IOException("Choose a valid country.");return Load("vless-public-"+code.ToLowerInvariant(),refresh,ParseVless,()=>Fetch(Base+"by-country/v2ray-base64-"+code+".txt",4*1024*1024,token),token);}
    public static Task<List<ProxyProfile>> Outline(bool refresh,CancellationToken token)=>Load("outline-public",refresh,ParseOutline,()=>Fetch("https://www.vpnbook.com/freevpn/outline-vpn",1024*1024,token),token);
}

public static class ProxyQuality {
    public static async Task<long> Measure(ProxyProfile profile,CancellationToken token){try{string ip=await profile.Resolve(token);using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(1200);using var socket=new TcpClient();long start=System.Diagnostics.Stopwatch.GetTimestamp();await socket.ConnectAsync(ip,profile.Port,deadline.Token);return Math.Max(1,(long)System.Diagnostics.Stopwatch.GetElapsedTime(start).TotalMilliseconds);}catch when(!token.IsCancellationRequested){return -1;}}
}
