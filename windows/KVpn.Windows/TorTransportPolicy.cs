using System.Diagnostics;
using System.IO;
using System.Net.Http;
using System.Net.Sockets;
namespace KVpn.Windows;
internal static class TorTransportPolicy {
 internal static IReadOnlyList<string> Candidates(string saved)=>new[]{saved[..(saved.LastIndexOf(':')+1)]+"500","188.114.99.1:500","188.114.98.1:500",saved}.Distinct(StringComparer.OrdinalIgnoreCase).ToArray();
 internal static async Task<Profile?> Select(Profile saved,Func<Profile,CancellationToken,Task<bool>> verify,Action<int> progress,CancellationToken token){
  var watch=Stopwatch.StartNew();int attempt=0;
  foreach(string route in Candidates(saved.Endpoint)){
   token.ThrowIfCancellationRequested();var remaining=TimeSpan.FromSeconds(30)-watch.Elapsed;if(remaining<=TimeSpan.Zero)break;
   var candidate=saved with{Endpoint=route};progress(++attempt);
   try{if(await WarpRoutePolicy.Probe(ct=>verify(candidate,ct),WarpRoutePolicy.Budget(remaining,TimeSpan.FromSeconds(7)),token))return candidate;}
   catch(Exception error)when(error is IOException or HttpRequestException or SocketException){}
  }return null;
 }
}
