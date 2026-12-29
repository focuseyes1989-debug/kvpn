using System.Text.RegularExpressions;

namespace KVpn.Windows;

/// Bounded in-memory timeline. Only generated labels and validated numbers enter the log.
internal sealed class NetworkHistory {
    internal enum Kind {Info,Retry,Connected,Failed}
    internal record Entry(string Time,string Message,Kind Level);
    readonly Queue<Entry> rows=new();
    readonly Func<long> now;
    long started;
    VpnController.State? previous;
    string last="";
    int revision;
    internal NetworkHistory(Func<long>? clock=null){now=clock??(()=>Environment.TickCount64);}
    internal (int Version,Entry[]? Rows) Read(int seen){
        lock(rows)return (revision,revision==seen?null:rows.ToArray());
    }
    internal void Clear(){lock(rows){rows.Clear();revision++;}}
    static string Name(string mode)=>mode switch{
        "warp"=>"WARP","dns"=>"DNS only","tor"=>"Tor","vip"=>"VIP","openvpn"=>"OpenVPN",
        "openvpn-private" or "openvpn-managed"=>"VIP OpenVPN","lightway"=>"Lightway","psiphon"=>"Psiphon",
        "vless" or "vless-public"=>"REALITY","shadowsocks"=>"Shadowsocks","outline"=>"Outline","trojan"=>"Trojan",_=>"VPN"
    };
    static string Failure(string text){
        if(text.Contains("engine stopped"))return "engine stopped";
        if(text.Contains("denied"))return "access denied";
        if(text.Contains("expired")||text.Contains("no longer active"))return "access expired or inactive";
        if(text.Contains("registration"))return "registration failed";
        if(text.Contains("first setup 1/3"))return "setup routes unavailable";
        if(text.Contains("timed out")||text.Contains("timeout"))return "timeout";
        if(text.Contains("verif"))return "verification failed";
        if(text.Contains("dns"))return "DNS lookup failed";
        return "connection error";
    }
    static string Progress(string text,int port,out Kind level){
        level=Kind.Info;
        if(text.StartsWith("checking original isp"))return "Checking original ISP";
        if(text.StartsWith("warp unavailable")){level=Kind.Retry;return "Switching to REALITY";}
        if(text.StartsWith("first setup · 2/3")||text.StartsWith("creating this"))return "Creating device profile";
        if(text.Contains("recover"))return "Checking recovery routes";
        if(text.StartsWith("verifying"))return "Verifying connection";
        if(text.StartsWith("refreshing"))return "Refreshing servers";
        if(text.StartsWith("connecting tor")){
            var percent=Regex.Match(text,@"\b([0-9]{1,3})%$");
            return "Building circuit"+(text.Contains("via warp")?" via WARP":"")+(percent.Success?" · "+percent.Value:"");
        }
        var match=Regex.Match(text,@"\b(route|retry|server) ([0-9]{1,3})(?![0-9.])");
        if(match.Success){
            if(match.Groups[2].Value!="1"||text.Contains("retry"))level=Kind.Retry;
            string stage=text.StartsWith("first setup · 1/3")?"Setup":text.StartsWith("first setup · 3/3")?"Personal":text.Contains("slow-network")?"Slow retry":match.Groups[1].Value=="server"?"Server":"Route";
            return stage+" "+match.Groups[2].Value+(port>0?" · UDP "+port:"");
        }
        return text.Contains("warp transport")?"Connecting via WARP":"Connecting";
    }
    internal void Observe(VpnController.State state,string mode,string message,string endpoint){
        lock(rows){
            var before=previous;
            string text=message.ToLowerInvariant();
            int port=0;
            if(mode=="warp"&&ushort.TryParse(endpoint[(endpoint.LastIndexOf(':')+1)..],out var udp))port=udp;
            var level=Kind.Info;
            string detail;
            switch(state){
                case VpnController.State.Connecting:
                    if(before!=state)started=now();
                    detail=Progress(text,port,out level);break;
                case VpnController.State.Connected:
                    if(before==state)return;
                    level=Kind.Connected;
                    detail="Connected"+(port>0?" · UDP "+port:"");break;
                case VpnController.State.Error:
                    level=Kind.Failed;detail="Failed · "+Failure(text);break;
                default:
                    if(before==state)return;
                    detail=before==VpnController.State.Connecting?"Canceled":before==VpnController.State.Connected?"Disconnected":"Not connected";break;
            }
            if(before==VpnController.State.Connecting&&state is VpnController.State.Connected or VpnController.State.Error)
                detail+=" · "+((now()-started)/1000d).ToString("0.0",System.Globalization.CultureInfo.InvariantCulture)+" s";
            previous=state;
            string label=Name(mode)+" · "+detail;
            if(label==last)return;
            last=label;
            rows.Enqueue(new(DateTime.Now.ToString("HH:mm:ss"),label,level));
            if(rows.Count>80)rows.Dequeue();
            revision++;
        }
    }
}
