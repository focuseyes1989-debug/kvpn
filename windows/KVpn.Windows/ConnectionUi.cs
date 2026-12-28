using System.Net.NetworkInformation;
namespace KVpn.Windows;
/// <summary>Session byte deltas from K VPN-owned TUN adapters only; no physical-interface totals.</summary>
internal sealed class TunnelTraffic {
 internal sealed record Snapshot(string Id,long Download,long Upload,bool Active=true);
 readonly object gate=new();readonly Func<IReadOnlyList<Snapshot>> read;readonly Dictionary<string,Snapshot> previous=new();bool running;
 long download,upload;bool available;
 internal long Download{get{lock(gate)return download;}}internal long Upload{get{lock(gate)return upload;}}internal bool Available{get{lock(gate)return available;}}
 internal TunnelTraffic(Func<IReadOnlyList<Snapshot>>? source=null){read=source??ReadOwned;}
 internal void Begin(){lock(gate){download=upload=0;available=false;previous.Clear();foreach(var s in read())previous[s.Id]=s;running=true;}}
 internal void Sample(){lock(gate){if(!running)return;foreach(var s in read()){if(!s.Active)continue;if(previous.TryGetValue(s.Id,out var old)){download+=Delta(old.Download,s.Download);upload+=Delta(old.Upload,s.Upload);}else{download+=Math.Max(0,s.Download);upload+=Math.Max(0,s.Upload);}previous[s.Id]=s;available=true;}}}
 internal void End(){lock(gate){Sample();running=false;}}
 static long Delta(long before,long after)=>Math.Max(0,after>=before?after-before:after);
 internal static bool Owned(string name,IEnumerable<string> addresses)=>name.Equals("KVPN",StringComparison.OrdinalIgnoreCase)&&addresses.Contains("172.29.91.1")||name.Equals("KVPN-Lightway",StringComparison.OrdinalIgnoreCase)&&addresses.Contains("100.64.0.6");
 static IReadOnlyList<Snapshot> ReadOwned(){var result=new List<Snapshot>();try{foreach(var nic in NetworkInterface.GetAllNetworkInterfaces())try{
  if(!nic.Name.Equals("KVPN",StringComparison.OrdinalIgnoreCase)&&!nic.Name.Equals("KVPN-Lightway",StringComparison.OrdinalIgnoreCase))continue;
  bool active=nic.OperationalStatus is OperationalStatus.Up or OperationalStatus.Unknown&&Owned(nic.Name,nic.GetIPProperties().UnicastAddresses.Select(a=>a.Address.ToString()));var stats=nic.GetIPStatistics();result.Add(new(nic.Id,stats.BytesReceived,stats.BytesSent,active));
 }catch(NetworkInformationException){}catch(InvalidOperationException){}}catch(NetworkInformationException){}return result;}
}
internal static class ConnectionUi {
 internal static string Status(VpnController.State state,bool switching=false)=>switching?"Disconnecting…":state==VpnController.State.Connecting?"Connecting…":state==VpnController.State.Connected?"Connected":"Not connected";
 internal static string Bytes(long count){double n=Math.Max(0,count);string[] units={"B","KB","MB","GB","TB"};int i=0;while(n>=1024&&i<units.Length-1){n/=1024;i++;}return i==0?$"{n:0} B":$"{n:0.0} {units[i]}";}
 internal static string Location(string text,bool privateRoute)=>privateRoute?string.Join("\n",text.Split('\n').Where(line=>!line.TrimStart().StartsWith("VPN IP",StringComparison.OrdinalIgnoreCase))).Trim():text;
 internal static string Error(string? message,bool privateServer){string text=string.IsNullOrWhiteSpace(message)?"Could not connect. Check your network and try again.":message.Trim();text=new string(text.Where(c=>!char.IsControl(c)||c is '\n' or '\t').ToArray());if(privateServer)text=System.Text.RegularExpressions.Regex.Replace(text,@"(?<![\d.])(?:\d{1,3}\.){3}\d{1,3}(?![\d.])","[private server]");return text.Length>1200?text[..1200]+"…":text;}
}
/// <summary>One modal per error episode. Hidden-window failures wait until the app is reopened.</summary>
internal sealed class ConnectionErrorNotice {
 bool error,shown;string message="";
 internal bool Pending=>error&&!shown;
 internal void Observe(VpnController.State state,string text){if(state!=VpnController.State.Error){error=shown=false;message="";return;}if(!error){error=true;shown=false;message=text;}}
 internal bool Take(bool visible,out string text){text="";if(!visible||!error||shown)return false;shown=true;text=message;return true;}
}
