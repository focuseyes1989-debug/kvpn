using System.IO;
using System.Text.Json.Nodes;
namespace KVpn.Windows;
internal static class PrivateOpenVpnTests {
 internal static string Fixture(){string cert="-----BEGIN CERTIFICATE-----\nAAAA\n-----END CERTIFICATE-----";return "client\ndev tun\nproto udp\nremote 8.8.8.8 8443\nremote-cert-tls server\nverify-x509-name test-server name\ntls-version-min 1.2\ndata-ciphers AES-256-GCM:AES-128-GCM\ncipher AES-256-GCM\nauth SHA256\n<ca>\n"+cert+"\n</ca>\n<cert>\n"+cert+"\n</cert>\n<key>\n-----BEGIN PRIVATE KEY-----\nAAAA\n-----END PRIVATE KEY-----\n</key>\n<tls-crypt>\n-----BEGIN OpenVPN Static key V1-----\n"+new string('0',512)+"\n-----END OpenVPN Static key V1-----\n</tls-crypt>\n";}
 internal static int Run(){int count=0;void Check(bool condition,string detail){if(!condition)throw new Exception("Private OpenVPN: "+detail);count++;}
  string source=Fixture();var p=PrivateOpenVpnProfile.Parse(source);foreach(bool tun in new[]{false,true}){var root=JsonNode.Parse(p.Config(38273,tun))!;var endpoint=root["endpoints"]![0]!;Check((string?)endpoint["network"]=="udp"&&(bool)endpoint["block_ipv6"]!&&(bool)endpoint["route_no_pull"]!,"UDP route policy");Check((string?)endpoint["tls"]!["server_name"]=="test-server"&&(string?)endpoint["tls"]!["remote_certificate_tls"]=="server"&&(string?)endpoint["tls"]!["control_wrap"]!["type"]=="tls_crypt","TLS identity required");Check((string?)root["route"]!["final"]=="free-vpn"&&(string?)root["dns"]!["servers"]![0]!["detour"]=="free-vpn","No direct final/DNS bypass");}
  foreach(string bad in new[]{source+"up /tmp/run\n",source+"script-security 2\n",source+"plugin plugin.so\n",source+"comp-lzo\n",source+"auth-user-pass /tmp/password\n",source.Replace("proto udp","proto tcp"),source.Replace("remote-cert-tls server","remote-cert-tls client"),source.Replace("tls-version-min 1.2","tls-version-min 1.0"),source.Replace("8.8.8.8 8443","127.0.0.1 8443"),source.Replace("8.8.8.8 8443","192.168.1.1 8443"),source.Replace(" name\n"," subject\n"),source.Replace("AES-256-GCM","AES-256-CBC"),source+"remote 9.9.9.9 8443\n",source.Replace("<ca>","<ca>\nx\n</ca>\n<ca>"),source.Replace("<tls-crypt>","<tls-auth>"),new string('x',65537)}){try{PrivateOpenVpnProfile.Parse(bad);throw new Exception("Unsafe profile accepted");}catch(FormatException error){Check(!error.Message.Contains("AAAA"),"Generic import error");}}
  string v2=source.Replace("tls-crypt>","tls-crypt-v2>").Replace("OpenVPN Static key V1","OpenVPN tls-crypt-v2 client key");
  var v2root=JsonNode.Parse(PrivateOpenVpnProfile.Parse(v2).Config(38273,false))!;
  Check((string?)v2root["endpoints"]![0]!["tls"]!["control_wrap"]!["type"]=="tls_crypt_v2","Per-client control key");
  try{PrivateOpenVpnProfile.Parse(v2.Replace("client key","server key"));throw new Exception("Server control key accepted");}catch(FormatException){count++;}
  return count;
 }
}
