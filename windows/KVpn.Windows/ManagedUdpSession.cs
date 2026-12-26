using System.IO;
using System.Text.Json.Nodes;
namespace KVpn.Windows;
internal sealed class ManagedUdpSession:IDisposable {
 internal const string Slot="openvpn-managed";
 internal readonly JsonObject Account,Lease;internal readonly PrivateOpenVpnProfile Profile;
 readonly CancellationTokenSource stop=new();
 internal ManagedUdpSession(JsonObject a,JsonObject l){Account=a;Lease=l;Profile=PrivateOpenVpnProfile.Parse(l["profile"]!.GetValue<string>());if(Profile.Host!=a["host"]!.GetValue<string>())throw new IOException("Unexpected private UDP server.");}
 internal static JsonObject? Read(){try{return DeviceVip.Load(Slot);}catch{return null;}}
 internal static Task Activate(string key,CancellationToken ct)=>DeviceVip.Activate(key,ct,Slot,"openvpn_udp");
 internal static async Task<ManagedUdpSession> Start(CancellationToken ct){var a=await DeviceVip.Refresh(ct,Slot);if(a["license"]?["protocol"]?.GetValue<string>()!="openvpn_udp"||a["license"]?["status"]?.GetValue<string>()!="active")throw new IOException("OpenVPN UDP access is not active.");var l=await DeviceVip.Request(a,"POST","/v1/openvpn/session",new JsonObject(),ct);return new(a,l);}
 internal string Config(int port,bool tun){var r=JsonNode.Parse(Profile.Config(port,tun))!;r["endpoints"]![0]!["username"]=Lease["username"]!.GetValue<string>();r["endpoints"]![0]!["password"]=Lease["password"]!.GetValue<string>();return r.ToJsonString();}
 internal async Task Monitor(Action rejected){var last=DateTime.UtcNow;try{while(!stop.IsCancellationRequested){await Task.Delay(30000,stop.Token);try{await DeviceVip.Request(Account,"POST","/v1/openvpn/keepalive",new JsonObject{{"session",Lease["session"]!.GetValue<string>()}},stop.Token);last=DateTime.UtcNow;}catch(DeviceVip.ApiException e)when(e.Status==403){if(!stop.IsCancellationRequested)rejected();return;}catch(Exception e)when(e is IOException or System.Net.Http.HttpRequestException or OperationCanceledException){if(DateTime.UtcNow-last>TimeSpan.FromSeconds(90)){if(!stop.IsCancellationRequested)rejected();return;}}}}catch(OperationCanceledException){}}
 public void Dispose(){stop.Cancel();}
}
