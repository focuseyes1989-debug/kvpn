using System.IO;
namespace KVpn.Windows;
internal static class WarpFirstSetupTests {
 sealed class Fake {
  internal long Now;internal int Registered,Committed,Stopped;internal bool FailSetup,FailPersonal,FailRegistration,Denied,CancelProbe,CancelRegistration;internal readonly CancellationTokenSource Cancel=new();internal List<string> Events=[];internal string Target="PUBLIC-3",Host="188.114.98.1:1701";internal Profile? Saved,Pending;
  internal static Profile Profile(string name,string route)=>new(name,"test-public",["172.16.0.2/32"],[0,0,0],route);
  internal WarpFirstSetupPolicy.Operations Ops=>new(){Bootstrap=i=>Profile("PUBLIC-"+i,"188.114.99.1:500"),Probe=(p,own,ct)=>{
   Events.Add((own?"personal:":"setup:"+p.PrivateKey+":")+p.Endpoint);bool ok=own?!FailPersonal&&p.Endpoint=="188.114.99.1:500":!FailSetup&&p.PrivateKey==Target&&p.Endpoint==Host;Now+=ok?1:6000;if(CancelProbe)Cancel.Cancel();return Task.FromResult(ok);
  },Register=(route,ct)=>{Registered++;Events.Add("register");if(CancelRegistration)Cancel.Cancel();if(FailRegistration)throw new IOException("test unavailable");Now+=5;return Task.FromResult(Profile("PRIVATE-NEW",route));},Registered=(p,ct)=>{ct.ThrowIfCancellationRequested();Pending=p;return Task.CompletedTask;},Commit=(p,ct)=>{ct.ThrowIfCancellationRequested();if(p.PrivateKey!="PRIVATE-NEW")throw new Exception("Public setup promoted");Saved=p;Committed++;return Task.CompletedTask;},Stop=()=>{Stopped++;Events.Add("stop");},AccessDenied=()=>Denied};
  internal Task<Profile> Run(Profile? pending=null)=>WarpFirstSetupPolicy.Connect("188.114.99.1:500",0,Ops,Cancel.Token,pending,clock:()=>Now);
 }
 internal static int Run(){int count=0;void Check(bool c,string text){if(!c)throw new Exception("First setup: "+text);count++;}
  Check(WarpFirstSetupPolicy.Slots(2).SequenceEqual(new[]{2,3,0,1}),"four identity rotation");var routes=WarpFirstSetupPolicy.Routes("188.114.98.205:4500");Check(routes[0]=="188.114.99.1:500"&&routes.IndexOf("188.114.98.1:1701")<4,"port diversity early");Check(routes.Count==routes.Distinct().Count(),"unique routes");
  var good=new Fake();var result=good.Run().GetAwaiter().GetResult();Check(good.Registered==1&&good.Committed==1&&result.Endpoint=="188.114.99.1:500","personal verified independently");Check(good.Events.Contains("setup:PUBLIC-3:188.114.98.1:1701")&&good.Events.Contains("personal:188.114.98.1:1701")&&good.Events.Contains("personal:188.114.99.1:500"),"profiles/routes rotate before commit");Check(good.Pending?.PrivateKey=="PRIVATE-NEW"&&good.Saved?.PrivateKey=="PRIVATE-NEW","only registered personal identity persisted");
  Check(good.Events.Where(e=>e.StartsWith("setup:")).Take(3).SequenceEqual(new[]{"setup:PUBLIC-0:188.114.99.1:500","setup:PUBLIC-1:188.114.98.1:500","setup:PUBLIC-2:188.114.97.1:500"}),"port 500 hosts and profiles rotate");
  var slow=new Fake{Target="PUBLIC-1",Host="188.114.99.1:500"};slow.Run().GetAwaiter().GetResult();
  Check(slow.Committed==1&&slow.Events.Count(e=>e.StartsWith("setup:"))==9,"retry leading host with new identity");
  var bad=new Fake{FailSetup=true};try{bad.Run().GetAwaiter().GetResult();throw new Exception("Unverified setup accepted");}catch(IOException error){Check(error.Message.Contains("UDP")&&!error.Message.Contains("188.114")&&!error.Message.Contains("PUBLIC-"),"safe setup failure details");Check(bad.Registered==0&&bad.Committed==0&&bad.Stopped>0,"no registration without setup verification");}
  bad=new Fake{FailPersonal=true};try{bad.Run().GetAwaiter().GetResult();throw new Exception("Unverified personal accepted");}catch(IOException){Check(bad.Registered==1&&bad.Committed==0&&bad.Pending!=null,"pending retained without active promotion");}
  var retry=new Fake();retry.Run(Fake.Profile("PRIVATE-NEW","188.114.98.1:1701")).GetAwaiter().GetResult();Check(retry.Registered==0&&retry.Committed==1&&!retry.Events.Any(x=>x.StartsWith("setup:")),"resume pending without another registration");
  foreach(bool duringRegister in new[]{false,true}){var stop=new Fake{CancelProbe=!duringRegister,CancelRegistration=duringRegister};try{stop.Run().GetAwaiter().GetResult();throw new Exception("Cancel swallowed");}catch(OperationCanceledException){Check(stop.Committed==0&&stop.Pending==null&&stop.Stopped>0,"cancel before save/commit");}}
  bad=new Fake{Denied=true,FailSetup=true};try{bad.Run().GetAwaiter().GetResult();throw new Exception("Access denial swallowed");}catch(VpnAccessDeniedException){Check(bad.Registered==0&&bad.Committed==0,"Windows access denial propagates");}
  bad=new Fake{FailRegistration=true};try{bad.Run().GetAwaiter().GetResult();throw new Exception("Registration failure ignored");}catch(IOException){Check(bad.Registered>=1&&bad.Registered<=2&&bad.Committed==0,"bounded registration retries");}
  using(var canceled=new CancellationTokenSource()){canceled.Cancel();var stop=new Fake();try{WarpFirstSetupPolicy.Connect("188.114.99.1:500",0,stop.Ops,canceled.Token).GetAwaiter().GetResult();throw new Exception("Pre-cancel swallowed");}catch(OperationCanceledException){Check(stop.Events.Count==0,"pre-cancel starts no network");}}
  return count;
 }
 static int IndexOf(this IReadOnlyList<string> values,string value){for(int i=0;i<values.Count;i++)if(values[i]==value)return i;return int.MaxValue;}
}
