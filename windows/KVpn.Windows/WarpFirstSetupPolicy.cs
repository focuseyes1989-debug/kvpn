using System.IO;
using System.Net.Http;
namespace KVpn.Windows;
/// <summary>First-install coordinator. Public setup keys never become the active personal profile.</summary>
internal static class WarpFirstSetupPolicy {
 internal static readonly TimeSpan SetupBudget=TimeSpan.FromSeconds(120);
 internal sealed class Operations {
  internal required Func<int,Profile> Bootstrap;
  internal required Func<Profile,bool,CancellationToken,Task<bool>> Probe;
  internal required Func<string,CancellationToken,Task<Profile>> Register;
  internal required Func<Profile,CancellationToken,Task> Registered;
  internal required Func<Profile,CancellationToken,Task> Commit;
  internal Action<string> Progress=_=>{};
  internal required Action Stop;
  internal Func<bool> AccessDenied=()=>false;
 }
 internal static IReadOnlyList<int> Slots(int selected){int first=selected is >=0 and <4?selected:0;return Enumerable.Range(0,4).Select(i=>(first+i)%4).ToArray();}
 internal static IReadOnlyList<string> Routes(string saved){
  Profile.SplitEndpoint(saved);var list=new List<string>();var seen=new HashSet<string>(StringComparer.OrdinalIgnoreCase);
  void Add(string r){if(seen.Add(r))list.Add(r);}Add("188.114.99.1:500");Add("188.114.98.1:500");Add("188.114.97.1:500");
  Add("188.114.98.1:1701");Add("162.159.195.88:2408");Add("188.114.98.205:4500");
  if(!saved.StartsWith("engage.",StringComparison.OrdinalIgnoreCase))Add(saved);
  foreach(string r in WarpRoutePolicy.Candidates(saved))Add(r);return list;
 }
 static bool NetworkFailure(Exception e)=>e is IOException and not VpnAccessDeniedException or HttpRequestException or System.Net.Sockets.SocketException;
 internal static async Task<Profile> Connect(string saved,int selected,Operations ops,CancellationToken token,Profile? pending=null,TimeSpan? budget=null,Func<long>? clock=null){
  token.ThrowIfCancellationRequested();clock??=()=>Environment.TickCount64;long started=clock(),duration=(long)(budget??SetupBudget).TotalMilliseconds,end=started+duration,discoveryEnd=Math.Min(end,started+Math.Min(80000,Math.Max(10000,duration-20000)));
  using var overall=CancellationTokenSource.CreateLinkedTokenSource(token);overall.CancelAfter(budget??SetupBudget);var ct=overall.Token;bool committed=false;Profile? personal=pending;string setupRoute=pending?.Endpoint??"";int registrations=0;
  async Task<bool> Probe(Profile p,bool own,long deadline,TimeSpan maximum){
   ct.ThrowIfCancellationRequested();long remaining=deadline-clock();if(remaining<1500)return false;bool ok=false;
   try{ok=await WarpRoutePolicy.Probe(t=>ops.Probe(p,own,t),TimeSpan.FromMilliseconds(Math.Min(remaining,maximum.TotalMilliseconds)),ct);}
   catch(Exception e)when(NetworkFailure(e)){}
   ct.ThrowIfCancellationRequested();if(ok&&!overall.IsCancellationRequested&&clock()<end)return true;
   bool denied=ops.AccessDenied();ops.Stop();if(denied)throw new VpnAccessDeniedException("Windows denied the VPN engine network operation. Retry using the administrator launch.");return false;
  }
  try {
   var routes=Routes(saved);
   if(personal==null){
    var ids=Slots(selected);
    int width=Math.Min(8,routes.Count),attempts=0;
    var misses=new List<string>();
    // Interleave identities and hosts, giving the second sweep more time.
    for(int pass=0;pass<4;pass++){
     for(int i=0;i<(pass<2?width:routes.Count);i++){
      ct.ThrowIfCancellationRequested();if(discoveryEnd-clock()<2000)break;
      string route=routes[i];int slot=ids[(i+pass)%4];
      var maximum=pass==0?WarpRoutePolicy.FastProbe:WarpRoutePolicy.PatientProbe;
      long began=clock(),limit=Math.Min(discoveryEnd-began,(long)maximum.TotalMilliseconds);
      int port=Profile.SplitEndpoint(route).Item2;
      ops.Progress($"First setup · 1/3 · profile {slot+1} · UDP {port} · route {++attempts}");
      if(!await Probe(ops.Bootstrap(slot) with{Endpoint=route},false,discoveryEnd,maximum)){
       long elapsed=clock()-began;
       string reason=elapsed>=limit-100?"timeout":"not verified";
       misses.Add($"Profile {slot+1} · UDP {port} · {reason} ({elapsed}/{limit} ms)");
       continue;
      }
      long left=end-clock();if(left<3000)throw new IOException("First setup timed out before registration. Retry Connect.");
      using var registration=CancellationTokenSource.CreateLinkedTokenSource(ct);registration.CancelAfter(TimeSpan.FromMilliseconds(Math.Min(27000,left)));
      try{registrations++;personal=await ops.Register(route,registration.Token);ct.ThrowIfCancellationRequested();}
      catch(OperationCanceledException)when(!ct.IsCancellationRequested){personal=null;}
      catch(Exception e)when(NetworkFailure(e)){personal=null;}
      if(personal!=null){ops.Stop();await ops.Registered(personal,ct);setupRoute=route;break;}
      ops.Stop();if(registrations>=2)throw new IOException("Setup routes connected, but device registration failed. Retry Connect or import a WARP profile.");
     }
     if(personal!=null||discoveryEnd-clock()<2000)break;
    }
    if(personal==null){
     if(registrations>0)throw new IOException("First setup 2/3: device registration failed. Retry Connect.");
     throw new IOException($"First setup 1/3: no verified WARP route after {attempts} attempts. Try another network or Auto mode.\n"+string.Join("\n",misses.TakeLast(4)));
    }
   }
   ct.ThrowIfCancellationRequested();ops.Stop();
   var candidates=new[]{setupRoute}.Concat(routes).Distinct(StringComparer.OrdinalIgnoreCase).ToArray();long fastEnd=Math.Max(clock(),end-Math.Min(12000,Math.Max(0,(end-clock())/3)));
   for(int pass=0;pass<2;pass++)foreach(string route in candidates){
    ct.ThrowIfCancellationRequested();long deadline=pass==0?fastEnd:end;if(deadline-clock()<1500)break;
    var candidate=personal with{Endpoint=route};if(!await Probe(candidate,true,deadline,pass==0?WarpRoutePolicy.FastProbe:WarpRoutePolicy.PatientProbe))continue;
    ct.ThrowIfCancellationRequested();await ops.Commit(candidate,ct);committed=true;return candidate;
   }
   throw new IOException("The new personal profile could not be verified. Its encrypted pending copy is retained; retry Connect or try another network.");
  }catch(OperationCanceledException)when(!token.IsCancellationRequested){throw new IOException("First setup timed out. Retry Connect or try another network.");}
  finally{if(!committed)ops.Stop();}
 }
}
