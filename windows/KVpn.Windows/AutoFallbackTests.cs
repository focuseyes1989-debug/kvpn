using System.IO;
namespace KVpn.Windows;
internal static class AutoFallbackTests {
 internal static int Run(){
  int count=0;void Check(bool value,string message){if(!value)throw new Exception("Auto fallback: "+message);count++;}
  var events=new List<string>();
  AutoFallbackPolicy.Connect(_=>Task.FromResult(true),()=>events.Add("stop"),_=>{events.Add("reality");return Task.FromResult(true);},CancellationToken.None).GetAwaiter().GetResult();Check(events.Count==0,"verified WARP must not switch provider");
  AutoFallbackPolicy.Connect(_=>throw new IOException(),()=>events.Add("stop"),_=>{events.Add("reality");return Task.FromResult(true);},CancellationToken.None).GetAwaiter().GetResult();Check(events.SequenceEqual(new[]{"stop","reality"}),"teardown before fallback");
  events.Clear();using(var canceled=new CancellationTokenSource()){
   try{AutoFallbackPolicy.Connect(_=>{canceled.Cancel();return Task.FromResult(false);},()=>events.Add("stop"),_=>{events.Add("reality");return Task.FromResult(true);},canceled.Token).GetAwaiter().GetResult();throw new Exception("Cancellation swallowed");}catch(OperationCanceledException){Check(!events.Contains("reality"),"cancel during WARP must prevent fallback");}
  }
  using(var canceled=new CancellationTokenSource()){
   try{AutoFallbackPolicy.Connect(_=>Task.FromResult(false),canceled.Cancel,_=>{events.Add("reality");return Task.FromResult(true);},canceled.Token).GetAwaiter().GetResult();throw new Exception("Cancellation swallowed");}catch(OperationCanceledException){Check(!events.Contains("reality"),"cancel during teardown must prevent fallback");}
  }
  AutoFallbackPolicy.Connect(async token=>{await Task.Delay(Timeout.Infinite,token);return false;},()=>{},_=>Task.FromResult(true),CancellationToken.None,TimeSpan.FromMilliseconds(25)).GetAwaiter().GetResult();Check(true,"bounded WARP timeout allows fallback");
  try{AutoFallbackPolicy.Connect(_=>throw new VpnAccessDeniedException("denied"),()=>{},_=>{throw new Exception("must not fallback");},CancellationToken.None).GetAwaiter().GetResult();throw new Exception("Permission failure swallowed");}catch(VpnAccessDeniedException){count++;}
  try{AutoFallbackPolicy.Connect(_=>Task.FromResult(false),()=>{},_=>Task.FromResult(false),CancellationToken.None).GetAwaiter().GetResult();throw new Exception("Unverified result accepted");}catch(IOException){count++;}
  return count;
 }
}
