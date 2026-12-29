using System.Diagnostics;
using System.Net;
using System.Net.Http;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace KVpn.Windows;

internal sealed record IspSample(string Provider,string Asn,string Place,string Address,long Milliseconds){
    internal static IspSample Parse(string json,long ms){
        using var document=JsonDocument.Parse(json);
        string Field(string key){
            if(!document.RootElement.TryGetProperty(key,out var part)||part.ValueKind!=JsonValueKind.String)return "";
            string value=Regex.Replace(part.GetString()!,@"[\p{Cc}\p{Cf}]+"," ").Trim();
            return value[..Math.Min(value.Length,120)];
        }
        if(!IPAddress.TryParse(Field("ip"),out var ip))throw new FormatException();
        string org=Field("org"),country=Field("country"),city=Field("city");
        var match=Regex.Match(org,@"^(AS[0-9]{1,10})(?: +|$)");
        string name=org[match.Length..];
        return new(name.Length==0?"Unknown provider":name,match.Groups[1].Value,
            string.Join(" · ",new[]{country,city}.Where(x=>x.Length>0)),ip.ToString(),ms);
    }
    internal string IpLabel(bool hide)=>hide?"IP hidden":"IP  "+Address;
    internal string Meta=>
        (Asn.Length==0?"":Asn+" · ")+Milliseconds+" ms";
}

// A sample belongs to a single network or VPN session. Nothing is written to disk.
internal sealed class IspSlot {
    internal IspSample? Data;
    internal string Link="";
    internal bool Loading=>pending is {IsCompleted:false};
    private Task? pending;
    private long retryAt;
    private CancellationTokenSource? request;
    internal void Reset(){
        request?.Cancel();request=null;pending=null;Data=null;retryAt=0;Link="";
    }
    internal Task Check(string link,int? proxyPort,bool lightway,bool refresh){
        if(link!=Link)Reset();
        if(Loading||!refresh&&Environment.TickCount64<retryAt)return pending??Task.CompletedTask;
        Link=link;
        var source=new CancellationTokenSource(TimeSpan.FromSeconds(7));
        request=source;
        return pending=Fetch(source,proxyPort,lightway);
    }
    private async Task Fetch(CancellationTokenSource source,int? port,bool lightway){
        try{
            using var handler=new SocketsHttpHandler{AllowAutoRedirect=false,UseProxy=port.HasValue};
            if(port.HasValue){
                if(port.Value<=0)return;
                handler.Proxy=new WebProxy("http://127.0.0.1:"+port.Value);
            }else if(lightway){
                handler.ConnectCallback=async (ctx,token)=>{
                    var socket=new Socket(AddressFamily.InterNetwork,SocketType.Stream,ProtocolType.Tcp);
                    try{
                        socket.Bind(new IPEndPoint(IPAddress.Parse("100.64.0.6"),0));
                        await socket.ConnectAsync(ctx.DnsEndPoint,token);
                        return new NetworkStream(socket,true);
                    }catch{socket.Dispose();throw;}
                };
            }
            using var client=new HttpClient(handler){MaxResponseContentBufferSize=16384};
            client.DefaultRequestHeaders.UserAgent.ParseAdd("K-VPN-Windows/1.14.3");
            var sw=Stopwatch.StartNew();
            using var response=await client.GetAsync("https://ipinfo.io/json",source.Token);
            response.EnsureSuccessStatusCode();
            var sample=IspSample.Parse(await response.Content.ReadAsStringAsync(source.Token),sw.ElapsedMilliseconds);
            if(request==source)Data=sample;
        }catch(Exception e)when(e is HttpRequestException or OperationCanceledException or JsonException or FormatException or InvalidOperationException or System.IO.IOException){
            if(request==source)Data=null;
        }finally{
            if(request==source){request=null;retryAt=Environment.TickCount64+(Data==null?90000:900000);}
            source.Dispose();
        }
    }
    internal static string PhysicalLink(){
        try{
            var links=NetworkInterface.GetAllNetworkInterfaces()
                .Where(n=>n.OperationalStatus==OperationalStatus.Up&&n.NetworkInterfaceType is NetworkInterfaceType.Ethernet or NetworkInterfaceType.Wireless80211
                    &&!n.Name.StartsWith("KVPN",StringComparison.OrdinalIgnoreCase)&&n.GetIPProperties().GatewayAddresses.Count>0)
                .Select(n=>n.Id+":"+string.Join(",",n.GetIPProperties().UnicastAddresses.Select(a=>a.Address.ToString())));
            return string.Join("|",links.Order());
        }catch(NetworkInformationException){return "";}
    }
}
