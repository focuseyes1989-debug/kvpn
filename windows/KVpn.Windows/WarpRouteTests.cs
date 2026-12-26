using System.Diagnostics;
namespace KVpn.Windows;
internal static class WarpRouteTests {
    internal static int Run(){
        int count=0;void Check(bool condition,string detail){if(!condition)throw new Exception("WARP route policy: "+detail);count++;}
        var routes=WarpRoutePolicy.Candidates("188.114.98.205:4500");
        Check(routes[0]=="188.114.98.205:4500"&&routes[1]=="188.114.98.205:500","last verified endpoint first, then port 500");
        foreach(string route in routes)Profile.SplitEndpoint(route);
        Check(routes.Take(5).Contains("162.159.195.88:2408")&&routes.Take(6).Contains("188.114.98.1:1701"),"alternate UDP ports are attempted early");
        Check(routes.Contains("188.114.98.205:4500")&&routes.Contains("162.159.195.88:2408"),"fallback ports retained");
        Check(routes.Count==routes.Distinct().Count(),"no duplicate attempts");
        Check(WarpRoutePolicy.Candidates("[2606:4700::1]:2408")[1]=="[2606:4700::1]:500","IPv6 brackets retained");
        Check(WarpRoutePolicy.PatientCandidates("188.114.98.1:2408").Contains("188.114.98.1:2408"),"patient retry preserves saved fallback");
        Check(WarpRoutePolicy.Budget(TimeSpan.FromSeconds(2),WarpRoutePolicy.FastProbe)==TimeSpan.FromSeconds(2),"search deadline clamps route budget");
        Check(WarpRoutePolicy.Budget(TimeSpan.FromSeconds(-1),WarpRoutePolicy.FastProbe)==TimeSpan.Zero,"expired search cannot launch route");
        Check(!WarpRoutePolicy.Probe(_=>throw new Exception("must not run"),TimeSpan.Zero,CancellationToken.None).GetAwaiter().GetResult(),"zero-budget probe never runs");
        Check(WarpRoutePolicy.Probe(_=>Task.FromResult(true),WarpRoutePolicy.FastProbe,CancellationToken.None).GetAwaiter().GetResult(),"verified result accepted");
        var watch=Stopwatch.StartNew();
        bool result=WarpRoutePolicy.Probe(async token=>{
            // Proxy success and a stalled system trace must share one deadline.
            await Task.Delay(20,token);await Task.Delay(Timeout.Infinite,token);return true;
        },TimeSpan.FromMilliseconds(100),CancellationToken.None).GetAwaiter().GetResult();
        Check(!result&&watch.Elapsed<TimeSpan.FromSeconds(3),"shared deadline aborts a stalled second verification");
        using var canceled=new CancellationTokenSource();canceled.Cancel();
        try{WarpRoutePolicy.Probe(_=>Task.FromResult(true),WarpRoutePolicy.FastProbe,canceled.Token).GetAwaiter().GetResult();throw new Exception("cancellation swallowed");}
        catch(OperationCanceledException){count++;}
        using var cancelDuring=new CancellationTokenSource(TimeSpan.FromMilliseconds(50));
        try{WarpRoutePolicy.Probe(async token=>{await Task.Delay(Timeout.Infinite,token);return true;},TimeSpan.FromSeconds(5),cancelDuring.Token).GetAwaiter().GetResult();throw new Exception("active cancellation swallowed");}
        catch(OperationCanceledException){count++;}
        return count;
    }
}
