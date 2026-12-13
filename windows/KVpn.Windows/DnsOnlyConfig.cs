using System.Text.Json;
namespace KVpn.Windows;
/// <summary>Only synthetic DNS resolver routes enter KVPN; no default IP routes.</summary>
public static class DnsOnlyConfig {
 public static string Build(int port)=>JsonSerializer.Serialize(new {
  log=new {level="warn"},
  inbounds=new object[]{new {type="mixed",tag="local",listen="127.0.0.1",listen_port=port},new {type="tun",tag="dns-tun",interface_name="KVPN",address=new[]{"172.29.91.1/32","fdfe:dcba:9911::1/128"},mtu=1280,stack="gvisor",auto_route=true,strict_route=true,dns_mode="hijack",dns_address=new[]{"172.29.91.2","fdfe:dcba:9911::2"},route_address=new[]{"172.29.91.2/32","fdfe:dcba:9911::2/128"}}},
  outbounds=new[]{new {type="direct",tag="dns-direct"}},
  dns=new {servers=new[]{new {type="https",tag="secure-dns",server="1.1.1.1",server_port=443,path="/dns-query"}},final="secure-dns"},
  route=new {auto_detect_interface=true,rules=new object[]{new {inbound=new[]{"dns-tun"},port=53,action="hijack-dns"},new {action="reject"}}}
 });
 public static async Task Verify(CancellationToken token){
  byte[] query=[0,0,1,0,0,1,0,0,0,0,0,0,7,101,120,97,109,112,108,101,3,99,111,109,0,0,1,0,1];System.Security.Cryptography.RandomNumberGenerator.Fill(query.AsSpan(0,2));
  using var budget=CancellationTokenSource.CreateLinkedTokenSource(token);budget.CancelAfter(TimeSpan.FromSeconds(15));using var socket=new System.Net.Sockets.UdpClient();socket.Connect("172.29.91.2",53);await socket.SendAsync(query,budget.Token);var result=await socket.ReceiveAsync(budget.Token);byte[] answer=result.Buffer;
  if(answer.Length<12||answer[0]!=query[0]||answer[1]!=query[1]||(answer[2]&128)==0||(answer[3]&15)!=0||answer[6]*256+answer[7]==0)throw new System.IO.IOException("Encrypted DNS did not verify.");
  var addresses=await System.Net.Dns.GetHostAddressesAsync("example.com",budget.Token);if(addresses.Length==0)throw new System.IO.IOException("System DNS did not resolve.");
 }
}
