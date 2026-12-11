using System.Collections.Concurrent;
using System.Diagnostics;
using System.Net.Sockets;
namespace KVpn.Windows;
public sealed record GateQualityResult(IReadOnlyDictionary<string,long> Latency,IReadOnlySet<string> Tested,DateTimeOffset CheckedAt){
 public long Best(string country,IReadOnlyList<GateServer> all)=>all.Where(s=>s.Country==country&&Latency.ContainsKey(s.Ip)).Select(s=>Latency[s.Ip]).DefaultIfEmpty(long.MaxValue).Min();
 public string Label(string country,IReadOnlyList<GateServer> all)=>Best(country,all) is long ms&&ms!=long.MaxValue?$"TCP {ms} ms":all.Any(s=>s.Country==country&&Tested.Contains(s.Ip))?"TCP unreachable":"Not tested";
 public List<GateServer> Ordered(IReadOnlyList<GateServer> all,string? country,int limit){
  var sorted=all.Where(s=>country==null||s.Country==country).OrderBy(s=>Latency.GetValueOrDefault(s.Ip,long.MaxValue)).ThenByDescending(s=>s.Score).ToList();
  var picked=new List<GateServer>();var groups=new HashSet<string>();foreach(var s in sorted){string group=country==null?s.Country:s.Ip[..s.Ip.LastIndexOf('.')];if(groups.Add(group))picked.Add(s);if(picked.Count>=limit)return picked;}
  foreach(var s in sorted){if(!picked.Contains(s))picked.Add(s);if(picked.Count>=limit)break;}return picked;
 }
}
public static class GateQuality {
 public static Task<GateQualityResult> Scan(IReadOnlyList<GateServer> all,string? country,CancellationToken token)=>Scan(all,country,async(server,cancel)=>{
  var endpoint=server.Endpoint();if((string)endpoint["network"]!="tcp")return null;
  using var socket=new TcpClient(AddressFamily.InterNetwork);using var timeout=CancellationTokenSource.CreateLinkedTokenSource(cancel);timeout.CancelAfter(TimeSpan.FromMilliseconds(1200));var timer=Stopwatch.StartNew();await socket.ConnectAsync(server.Ip,(int)endpoint["server_port"],timeout.Token).ConfigureAwait(false);return (long?)Math.Max(1,timer.ElapsedMilliseconds);
 },token);
 internal static async Task<GateQualityResult> Scan(IReadOnlyList<GateServer> all,string? country,Func<GateServer,CancellationToken,Task<long?>> probe,CancellationToken token){
  var countries=all.Where(s=>country==null||s.Country==country).OrderByDescending(s=>s.Score).Select(s=>s.Country).Distinct().Take(20);
  var sample=countries.SelectMany(code=>all.Where(s=>s.Country==code).OrderByDescending(s=>s.Score).DistinctBy(s=>s.Ip[..s.Ip.LastIndexOf('.')]).Take(country==null?2:5)).ToList();
  using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(TimeSpan.FromSeconds(8));using var slots=new SemaphoreSlim(6);var latency=new ConcurrentDictionary<string,long>();var tested=new ConcurrentDictionary<string,bool>();
  await Task.WhenAll(sample.Select(async server=>{bool acquired=false;try{await slots.WaitAsync(deadline.Token).ConfigureAwait(false);acquired=true;long? ms=await probe(server,deadline.Token).ConfigureAwait(false);if(ms.HasValue){tested[server.Ip]=true;latency[server.Ip]=ms.Value;}}
   catch(OperationCanceledException)when(!token.IsCancellationRequested){if(!deadline.IsCancellationRequested)tested[server.Ip]=true;}
   catch(Exception e)when(e is SocketException or System.IO.IOException or FormatException){tested[server.Ip]=true;}
   finally{if(acquired)slots.Release();}})).ConfigureAwait(false);
  token.ThrowIfCancellationRequested();return new GateQualityResult(new Dictionary<string,long>(latency),tested.Keys.ToHashSet(),DateTimeOffset.Now);
 }
}
