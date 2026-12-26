using System.IO;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Text.RegularExpressions;
namespace KVpn.Windows;

public sealed class PrivateOpenVpnProfile {
 public string Host {get;}public int Port {get;}public string Name {get;}
 readonly Dictionary<string,string> options;
 PrivateOpenVpnProfile(Dictionary<string,string> values,string host,int port,string name){options=values;Host=host;Port=port;Name=name;}
 static FormatException Bad()=>new("Use a compatible private UDP .ovpn profile with inline certificates, tls-crypt and server-name verification.");
 public static PrivateOpenVpnProfile Parse(string text){
  if(text.Length>65536||text.Contains('\0'))throw Bad();var values=new Dictionary<string,string>();
  string rest=Regex.Replace(text.Replace("\r",""),@"<(ca|cert|key|tls-crypt-v2|tls-crypt)>\s*(.*?)\s*</\1>",m=>{if(!values.TryAdd(m.Groups[1].Value,m.Groups[2].Value))throw Bad();return "";},RegexOptions.Singleline);
  string[] allowed=["client","dev","proto","remote","remote-cert-tls","verify-x509-name","tls-version-min","data-ciphers","cipher","auth","mssfix","explicit-exit-notify","nobind","persist-key","persist-tun","verb","resolv-retry"];
  foreach(string raw in rest.Split('\n')){string line=raw.Trim();if(line.Length==0||line.StartsWith('#')||line.StartsWith(';'))continue;string[] parts=line.Split((char[]?)null,2,StringSplitOptions.RemoveEmptyEntries);if(!allowed.Contains(parts[0])||!values.TryAdd(parts[0],parts.Length==2?parts[1]:""))throw Bad();}
  string Get(string key,string fallback="")=>values.GetValueOrDefault(key,fallback);
  if(!new[]{"client","ca","cert","key"}.All(values.ContainsKey)||Get("client")!=""||Get("dev")!="tun"||Get("proto") is not ("udp" or "udp4")||Get("remote-cert-tls")!="server"||Get("tls-version-min") is not ("1.2" or "1.3")||Get("auth")!="SHA256")throw Bad();
  string[] remote=Get("remote").Split((char[]?)null,StringSplitOptions.RemoveEmptyEntries),verify=Get("verify-x509-name").Split((char[]?)null,StringSplitOptions.RemoveEmptyEntries);
  if(remote.Length!=2||!GateServer.IsPublicIp(remote[0])||!int.TryParse(remote[1],out int port)||port is <1 or >65535||verify.Length!=2||verify[1]!="name"||!Regex.IsMatch(verify[0],@"^[A-Za-z0-9_.-]{1,128}$"))throw Bad();
  var ciphers=Get("data-ciphers").Split(':');if(ciphers.Length is <1 or >2||ciphers.Distinct().Count()!=ciphers.Length||ciphers.Any(c=>c is not ("AES-256-GCM" or "AES-128-GCM"))||!ciphers.Contains(Get("cipher")))throw Bad();
  foreach(string key in new[]{"ca","cert"})if(!Get(key).StartsWith("-----BEGIN CERTIFICATE-----")||!Get(key).EndsWith("-----END CERTIFICATE-----"))throw Bad();
  if(!Regex.IsMatch(Get("key"),@"^-----BEGIN (?:RSA |EC )?PRIVATE KEY-----.*-----END (?:RSA |EC )?PRIVATE KEY-----$",RegexOptions.Singleline)||!Regex.IsMatch(Get("mssfix","1360"),@"^1[2-4][0-9]{2}$"))throw Bad();
  if(values.ContainsKey("tls-crypt")==values.ContainsKey("tls-crypt-v2"))throw Bad();
  string control=Get(values.ContainsKey("tls-crypt-v2")?"tls-crypt-v2":"tls-crypt"),kind=values.ContainsKey("tls-crypt-v2")?"OpenVPN tls-crypt-v2 client key":"OpenVPN Static key V1";
  if(!control.Contains("-----BEGIN "+kind+"-----")||!control.Contains("-----END "+kind+"-----"))throw Bad();
  foreach(string flag in new[]{"nobind","persist-key","persist-tun"})if(values.ContainsKey(flag)&&Get(flag)!="")throw Bad();
  if(values.ContainsKey("explicit-exit-notify")&&Get("explicit-exit-notify")!="1"||values.ContainsKey("resolv-retry")&&Get("resolv-retry")!="infinite"||values.ContainsKey("verb")&&!Regex.IsMatch(Get("verb"),"^[0-4]$"))throw Bad();
  return new(values,remote[0],port,verify[0]);
 }
 public object Endpoint()=>new{type="openvpn-client",tag="free-vpn",server=Host,server_port=Port,network="udp",data_ciphers=options["data-ciphers"].Split(':'),data_ciphers_fallback=options["cipher"],auth="SHA256",allow_compression="no",route_no_pull=true,system=false,block_ipv6=true,mss_fix=int.Parse(options.GetValueOrDefault("mssfix","1360")),explicit_exit_notify=1,tls=new{certificate=new[]{options["ca"]},client_certificate=new[]{options["cert"]},client_key=new[]{options["key"]},remote_certificate_tls="server",server_name=Name,server_name_type="name",version_min=options["tls-version-min"],control_wrap=new{type=options.ContainsKey("tls-crypt-v2")?"tls_crypt_v2":"tls_crypt",key=new[]{options[options.ContainsKey("tls-crypt-v2")?"tls-crypt-v2":"tls-crypt"]}}}};
 public string Config(int port,bool tun){var root=JsonNode.Parse(Profile.Parse(ProfileVault.Bootstrap(0)).EngineConfig(port,tun))!;root["log"]!["level"]="warn";root["endpoints"]=new JsonArray(JsonSerializer.SerializeToNode(Endpoint()));root["route"]!["final"]="free-vpn";root["dns"]!["servers"]![0]!["detour"]="free-vpn";root["dns"]!["strategy"]="ipv4_only";return root.ToJsonString();}
}
