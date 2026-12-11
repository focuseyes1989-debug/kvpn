using System.Globalization;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Text.RegularExpressions;
namespace KVpn.Windows;
public sealed record GateServer(string Ip,string Country,long Score,string Config) {
    public string Name=>new RegionInfo(Country).EnglishName;
    public Dictionary<string,object> Endpoint(){
        if(Config.Length>65536)throw new FormatException("Oversized server profile.");
        var blocks=new Dictionary<string,string>();string text=Regex.Replace(Config,@"<(ca|cert|key)>\s*(.*?)\s*</\1>",m=>{if(!blocks.TryAdd(m.Groups[1].Value,m.Groups[2].Value))throw new FormatException("Duplicate certificate.");return "";},RegexOptions.Singleline);
        var options=new Dictionary<string,string>();
        foreach(string raw in text.Split('\n')){string line=raw.Trim();if(line.Length==0||line.StartsWith('#')||line.StartsWith(';'))continue;var parts=line.Split((char[]?)null,2,StringSplitOptions.RemoveEmptyEntries);if(!new[]{"dev","proto","remote","cipher","data-ciphers","auth","resolv-retry","nobind","persist-key","persist-tun","client","verb"}.Contains(parts[0])||!options.TryAdd(parts[0],parts.Length==2?parts[1]:""))throw new FormatException("Unsupported server profile.");}
        if(options.GetValueOrDefault("dev")!="tun"||!blocks.ContainsKey("ca")||!blocks.ContainsKey("cert")||!blocks.ContainsKey("key"))throw new FormatException("Incomplete server profile.");
        string[] remote=options.GetValueOrDefault("remote","").Split(' ',StringSplitOptions.RemoveEmptyEntries);
        if(remote.Length!=2||remote[0]!=Ip||!IsPublicIp(Ip)||!int.TryParse(remote[1],out int port)||port is <1 or >65535)throw new FormatException("Invalid server address.");
        string network=options.GetValueOrDefault("proto","");if(network is not ("tcp" or "udp"))throw new FormatException("Unsupported transport.");
        string cipher=options.GetValueOrDefault("cipher","");if(cipher is not ("AES-128-CBC" or "AES-192-CBC" or "AES-256-CBC"))throw new FormatException("Unsupported encryption.");
        string auth=options.GetValueOrDefault("auth","");if(auth is not ("SHA1" or "SHA256" or "SHA384" or "SHA512"))throw new FormatException("Unsupported authentication.");
        return new(){{"type","openvpn-client"},{"tag","free-vpn"},{"server",Ip},{"server_port",port},{"network",network},{"data_ciphers_fallback",cipher},{"data_ciphers",new[]{cipher}},{"auth",auth},{"block_ipv6",true},{"tls",new{certificate=blocks["ca"],client_certificate=blocks["cert"],client_key=blocks["key"],remote_certificate_tls="server"}}};
    }
    internal static bool IsPublicIp(string value){if(!IPAddress.TryParse(value,out var ip)||ip.AddressFamily!=System.Net.Sockets.AddressFamily.InterNetwork)return false;var b=ip.GetAddressBytes();return b[0]!=0&&b[0]!=10&&b[0]!=127&&b[0]<224&&!(b[0]==169&&b[1]==254)&&!(b[0]==172&&b[1]>=16&&b[1]<=31)&&!(b[0]==192&&b[1]==168)&&!(b[0]==100&&b[1]>=64&&b[1]<=127);}
    public string EngineConfig(int port,bool tun){var root=JsonNode.Parse(Profile.Parse(ProfileVault.Bootstrap(0)).EngineConfig(port,tun))!;root["log"]!["level"]="debug";root["route"]!["auto_detect_interface"]=tun;root["endpoints"]=JsonSerializer.SerializeToNode(new[]{Endpoint()});root["route"]!["final"]="free-vpn";root["dns"]!["servers"]![0]!["detour"]="free-vpn";root["dns"]!["strategy"]="ipv4_only";return root.ToJsonString();}
}
public sealed record GateDirectoryResult(List<GateServer> Servers,string Source);
public static class GateDirectory {
    private static GateDirectoryResult? recent;
    public static async Task<GateDirectoryResult> Load(CancellationToken token){
        using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(TimeSpan.FromSeconds(10));
        try{var servers=await Fetch(deadline.Token).ConfigureAwait(false);if(servers.Count==0)throw new IOException("Empty directory.");return recent=new(servers,"Live directory");}
        catch(Exception error)when(!token.IsCancellationRequested&&(error is IOException or HttpRequestException or OperationCanceledException)){
            if(recent!=null)return new(recent.Servers,"Cached directory (this session)");
            var assembly=typeof(GateDirectory).Assembly;
            using var csv=new StreamReader(assembly.GetManifestResourceStream(assembly.GetManifestResourceNames().Single(n=>n.EndsWith("vpngate-directory.csv")))!);
            using var stamp=new StreamReader(assembly.GetManifestResourceStream(assembly.GetManifestResourceNames().Single(n=>n.EndsWith("vpngate-directory-time.txt")))!);
            var servers=Parse(await csv.ReadToEndAsync(token));if(servers.Count==0)throw new IOException("No cached servers.");
            return new(servers,"Cached directory · "+(await stamp.ReadToEndAsync(token)).Trim()[..10]);
        }
    }
    public static async Task<List<GateServer>> Fetch(CancellationToken token){using var client=new HttpClient(new HttpClientHandler{UseProxy=false}){Timeout=TimeSpan.FromSeconds(20)};using var response=await client.GetAsync("https://www.vpngate.net/api/iphone/",HttpCompletionOption.ResponseHeadersRead,token);response.EnsureSuccessStatusCode();using var stream=await response.Content.ReadAsStreamAsync(token);using var memory=new MemoryStream();byte[] buffer=new byte[8192];int n;while((n=await stream.ReadAsync(buffer,token))>0){if(memory.Length+n>8*1024*1024)throw new IOException("Server directory is too large.");memory.Write(buffer,0,n);}return Parse(Encoding.UTF8.GetString(memory.ToArray()));}
    public static List<GateServer> Parse(string csv){if(csv.Length>8*1024*1024)throw new FormatException("Oversized directory.");var result=new List<GateServer>();foreach(string line in csv.Split('\n')){if(line.StartsWith('*')||line.StartsWith('#')||string.IsNullOrWhiteSpace(line))continue;var row=Csv(line.TrimEnd('\r'));if(row.Count!=15||!Regex.IsMatch(row[6],"^[A-Z]{2}$")||!GateServer.IsPublicIp(row[1])||row[14].Length>90000)continue;try{_ =new RegionInfo(row[6]);var server=new GateServer(row[1],row[6],long.TryParse(row[2],out long score)?score:0,Encoding.UTF8.GetString(Convert.FromBase64String(row[14])));server.Endpoint();result.Add(server);}catch(Exception e)when(e is FormatException or ArgumentException){}if(result.Count>=2000)break;}return result.DistinctBy(x=>x.Ip).ToList();}
    internal static List<string> Csv(string line){var fields=new List<string>();var value=new StringBuilder();bool quoted=false;for(int i=0;i<line.Length;i++){char c=line[i];if(c=='"'){if(quoted&&i+1<line.Length&&line[i+1]=='"'){value.Append('"');i++;}else quoted=!quoted;}else if(c==','&&!quoted){fields.Add(value.ToString());value.Clear();}else value.Append(c);}if(quoted)return [];fields.Add(value.ToString());return fields;}
}
