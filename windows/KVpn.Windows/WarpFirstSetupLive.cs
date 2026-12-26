using System.IO;
using System.Security.Cryptography;
using System.Text.Json;
namespace KVpn.Windows;
/// <summary>Explicit proxy-only diagnostic with encrypted test storage in the application workspace.</summary>
internal static class WarpFirstSetupLive {
 internal static async Task Run(){
  if(!Preferences.Load().TermsAccepted)throw new IOException("Accept the existing WARP setup notice before this diagnostic.");
  string folder=AppContext.BaseDirectory;
  var vault=new ProfileVault(Path.Combine(folder,"first-setup-private-test"));
  string[] retained={"personal.bin","imported.bin","pending.bin","settings.json","device-vip.secret","lightway-managed.secret","openvpn-managed.secret"};
  string? Hash(string name){string path=Path.Combine(ProfileVault.DirectoryPath,name);return File.Exists(path)?Convert.ToHexString(SHA256.HashData(File.ReadAllBytes(path))):null;}
  var before=retained.ToDictionary(n=>n,Hash);
  void Stage(string value)=>File.AppendAllText(Path.Combine(folder,"first-setup-live-progress.txt"),value+Environment.NewLine);
  using var engine=new Engine();using var timeout=new CancellationTokenSource(TimeSpan.FromSeconds(150));int probes=0,registered=0;bool forced=false,rotated=false;var watch=System.Diagnostics.Stopwatch.StartNew();
  var ops=new WarpFirstSetupPolicy.Operations{
   Bootstrap=i=>Profile.Parse(ProfileVault.Bootstrap(i)),
   Probe=async(p,personal,ct)=>{probes++;if(!personal&&!forced){forced=true;Stage("Controlled unavailable initial setup candidate");return false;}if(!personal)rotated=true;Stage((personal?"Personal":"Setup")+" probe "+probes+" · "+p.Endpoint);await engine.Start(p,false,ct);return await engine.Verify(ct);},
   Register=async(route,ct)=>{registered++;Stage("Registering through verified setup proxy");return await engine.Register(route,ct);},
   Registered=(p,ct)=>{ct.ThrowIfCancellationRequested();vault.Save("pending",p);return Task.CompletedTask;},
   Commit=(p,ct)=>{ct.ThrowIfCancellationRequested();vault.Save("personal",p);return Task.CompletedTask;},Stop=engine.Stop,AccessDenied=()=>engine.NetworkAccessDenied
  };
  try{
   var result=await WarpFirstSetupPolicy.Connect("188.114.99.1:500",0,ops,timeout.Token);if(!rotated||registered!=1)throw new IOException("Setup rotation/registration did not complete as expected.");
   var saved=vault.Load("personal");if(saved.PrivateKey!=result.PrivateKey||saved.Endpoint!=result.Endpoint)throw new IOException("Isolated DPAPI profile did not match verified result.");
   using var client=engine.Client();await client.GetStringAsync("https://example.com/",timeout.Token);
   if(retained.Any(n=>before[n]!=Hash(n)))throw new IOException("A retained profile/settings file changed during the test.");
   File.WriteAllText(Path.Combine(folder,"first-setup-live-results.json"),JsonSerializer.Serialize(new{verified=true,profileRotated=rotated,registrations=registered,probes,elapsedMs=watch.ElapsedMilliseconds,endpoint=result.Endpoint,storage="workspace DPAPI slots",existingDataRetained=true,systemTunTested=false}));Stage("First setup proxy diagnostic passed; retained data unchanged");
  }finally{engine.Stop();}
 }
}
