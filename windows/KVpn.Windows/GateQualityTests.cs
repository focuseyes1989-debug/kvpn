using System.IO;
namespace KVpn.Windows;
internal static class GateQualityTests {
 internal static int Run(){
  int count=0;void Check(bool ok,string name){if(!ok)throw new IOException("Quality test failed: "+name);count++;}
  var jp=new GateServer("8.8.8.8","JP",1000,"");var us=new GateServer("1.1.1.1","US",100,"");var all=new[]{jp,us};
  var ranked=GateQuality.Scan(all,null,(s,t)=>Task.FromResult<long?>(s.Country=="JP"?300:40),CancellationToken.None).GetAwaiter().GetResult();
  Check(ranked.Ordered(all,null,5)[0].Country=="US","measured latency before score");Check(ranked.Label("US",all)=="TCP 40 ms","sample displayed");
  Check(ranked.Ordered(all,"JP",5).Count==1&&ranked.Ordered(all,"JP",5)[0].Country=="JP","manual country boundary");
  var empty=new GateQualityResult(new Dictionary<string,long>(),new HashSet<string>(),DateTimeOffset.Now);
  Check(empty.Label("JP",all)=="Not tested","unmeasured is not slow");Check(empty.Ordered(all,null,5)[0].Country=="JP","directory fallback");
  var failed=GateQuality.Scan(all,null,(s,t)=>throw new IOException("unreachable"),CancellationToken.None).GetAwaiter().GetResult();Check(failed.Label("JP",all)=="TCP unreachable","failed reachability distinct");
  var udp=GateQuality.Scan(all,null,(s,t)=>Task.FromResult<long?>(null),CancellationToken.None).GetAwaiter().GetResult();Check(udp.Label("JP",all)=="Not tested","UDP not measured");
  using var canceled=new CancellationTokenSource();canceled.Cancel();try{GateQuality.Scan(all,null,(s,t)=>Task.FromResult<long?>(1),canceled.Token).GetAwaiter().GetResult();throw new IOException("Cancellation ignored");}catch(OperationCanceledException){count++;}
  return count;
 }
}
