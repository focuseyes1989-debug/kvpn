using System.Net;
using System.Text.Json;
using System.Text.RegularExpressions;
namespace KVpn.Windows;
public sealed record Profile(string PrivateKey,string PublicKey,string[] Addresses,int[] Reserved,string Endpoint,string? PresharedKey=null) {
    public static Profile Parse(string text){
        if(text.Length>65536)throw new FormatException("Profile must be smaller than 64 KB.");
        var values=new Dictionary<string,List<string>>(StringComparer.OrdinalIgnoreCase);string section="";int peers=0;
        foreach(var raw in text.Split('\n')){var line=raw.Trim().Trim('﻿');if(line.StartsWith('#')||line.StartsWith(';')||line.Length==0)continue;
            if(line.StartsWith('[')){section=line;if(section=="[Peer]")peers++;continue;}
            int eq=line.IndexOf('=');if(eq<0)continue;string key=section+line[..eq].Trim();if(!values.TryGetValue(key,out var list))values[key]=list=[];list.Add(line[(eq+1)..].Split('#')[0].Trim());}
        string Get(string key,bool optional=false){if(values.TryGetValue(key,out var v)&&v.Count==1)return v[0];if(optional)return "";throw new FormatException("Invalid or missing "+key);}
        if(peers!=1)throw new FormatException("Choose a profile with one WireGuard peer.");
        string priv=Get("[Interface]PrivateKey"),pub=Get("[Peer]PublicKey");Key(priv);Key(pub);
        string psk=Get("[Peer]PresharedKey",true);if(psk!="")Key(psk);
        string[] addresses=Get("[Interface]Address").Split(',').Select(s=>s.Trim()).ToArray();
        foreach(string address in addresses){var a=address.Split('/');if(a.Length!=2||!IPAddress.TryParse(a[0],out var ip)||!int.TryParse(a[1],out int prefix)||prefix<0||prefix>(ip.AddressFamily==System.Net.Sockets.AddressFamily.InterNetwork?32:128))throw new FormatException("Invalid interface address.");}
        var allowed=Get("[Peer]AllowedIPs").Split(',').Select(x=>x.Trim()).ToArray();if(!allowed.Contains("0.0.0.0/0")||!allowed.Contains("::/0"))throw new FormatException("A full IPv4 and IPv6 WARP profile is required.");
        int[] reserved=[0,0,0];string r=Get("[Interface]Reserved",true);if(r!=""){reserved=r.Split(',').Select(x=>int.Parse(x.Trim())).ToArray();if(reserved.Length!=3||reserved.Any(x=>x<0||x>255))throw new FormatException("Reserved needs three bytes.");}
        string ep=Get("[Peer]Endpoint");SplitEndpoint(ep);
        return new(priv,pub,addresses,reserved,ep,psk==""?null:psk);
    }
    public static void Key(string key){if(Convert.FromBase64String(key).Length!=32)throw new FormatException("Invalid WireGuard key.");}
    public static (string,int) SplitEndpoint(string value){int split=value.LastIndexOf(':');if(split<1||!int.TryParse(value[(split+1)..],out int port)||port<1||port>65535)throw new FormatException("Invalid endpoint.");string host=value[..split].Trim('[',']');if(!IPAddress.TryParse(host,out _)&&Uri.CheckHostName(host)!=UriHostNameType.Dns)throw new FormatException("Invalid endpoint host.");return(host,port);}
    public string EngineConfig(int proxyPort,bool tun){
        var (host,port)=SplitEndpoint(Endpoint);
        var peer=new Dictionary<string,object?>{{"address",host},{"port",port},{"public_key",PublicKey},{"allowed_ips",new[]{"0.0.0.0/0","::/0"}},{"persistent_keepalive_interval",25},{"reserved",Reserved}};
        if(PresharedKey!=null)peer["pre_shared_key"]=PresharedKey;
        var inbound=new List<object>{new{type="mixed",tag="local",listen="127.0.0.1",listen_port=proxyPort}};
        if(tun)inbound.Add(new{type="tun",tag="tun",interface_name="KVPN",address=new[]{"172.29.91.1/30","fdfe:dcba:9911::1/126"},mtu=1280,auto_route=true,strict_route=true});
        return JsonSerializer.Serialize(new{log=new{level="warn",timestamp=false},dns=new{servers=new[]{new{type="https",tag="secure-dns",server="1.1.1.1",server_port=443,path="/dns-query",detour="warp"}},final="secure-dns",strategy="prefer_ipv4"},inbounds=inbound,endpoints=new[]{new{type="wireguard",tag="warp",system=false,mtu=1280,address=Addresses,private_key=PrivateKey,peers=new[]{peer}}},route=new{auto_detect_interface=true,final="warp",default_domain_resolver="secure-dns",rules=new object[]{new{action="sniff"},new{protocol="dns",action="hijack-dns"}}}});
    }
}
