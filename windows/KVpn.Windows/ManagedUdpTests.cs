using System.Text.Json.Nodes;
namespace KVpn.Windows;
internal static class ManagedUdpTests {
 internal static int Run(){int count=0;void Check(bool ok){if(!ok)throw new Exception("Managed UDP configuration/selection check failed");count++;}
  using var session=new ManagedUdpSession(new JsonObject{{"host","8.8.8.8"}},new JsonObject{{"profile",PrivateOpenVpnTests.Fixture()},{"username","test-session-only"},{"password","test-not-a-secret"}});
  foreach(bool tun in new[]{false,true}){var root=JsonNode.Parse(session.Config(38273,tun))!;var ep=root["endpoints"]![0]!;Check(ep["username"]!.GetValue<string>()=="test-session-only"&&ep["password"]!.GetValue<string>()=="test-not-a-secret"&&ep["network"]!.GetValue<string>()=="udp"&&ep["tls"]!["server_name"]!.GetValue<string>()=="test-server");}
  Check(VpnController.SupportsMode("openvpn-managed")&&!VpnController.SupportsMode("invalid"));using var vpn=new VpnController();vpn.Preferences.FreeVpn=true;vpn.Preferences.ProxyMode="openvpn-managed";Check(vpn.Mode=="openvpn-managed"&&vpn.SelectedMode=="openvpn-managed");return count;
 }
}
