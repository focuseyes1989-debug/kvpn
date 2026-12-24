using System.Diagnostics;
using System.IO;
using System.Net.Http;
using System.Security.Cryptography;
using System.Text.Json;
namespace KVpn.Windows;
internal static class TorSpeedTests {
 internal static async Task Run(bool warp){
  string file=Path.Combine(AppContext.BaseDirectory,warp?"tor-speed-warp.json":"tor-speed-direct.json"),progress=Path.ChangeExtension(file,".progress.txt");
  void Report(string message)=>File.AppendAllText(progress,DateTimeOffset.UtcNow.ToString("O")+" "+message+Environment.NewLine);
  File.WriteAllText(progress,"");using var budget=new CancellationTokenSource(TimeSpan.FromMinutes(4));var token=budget.Token;using var engine=new Engine();using var tor=new TorProcess();var watch=Stopwatch.StartNew();bool verified=false;string stage="Transport setup";
  try{
   var preferences=Preferences.Load();if(!preferences.TorTerms)throw new IOException("Existing Tor consent is required.");Profile? selected=null;
   if(warp){if(!preferences.TermsAccepted)throw new IOException("Existing WARP consent is required.");var vault=new ProfileVault();if(!vault.Exists("personal"))throw new IOException("No personal WARP profile.");selected=await TorTransportPolicy.Select(vault.Load("personal"),async(candidate,ct)=>{await engine.Start(candidate,false,ct);return await engine.Verify(ct);},i=>Report("Checking WARP route "+i),token);engine.Stop();if(selected==null)throw new IOException("No verified WARP route.");Report("Verified WARP endpoint "+selected.Endpoint);}
   int socks=TorRuntime.ReservePort(),relay=TorRuntime.ReservePort();while(relay==socks)relay=TorRuntime.ReservePort();string password=Guid.NewGuid().ToString("N");
   await engine.StartConfig(port=>TorConfig.Build(port,socks,relay,password,false,selected),token);
   stage="Tor bootstrap";await tor.Start(socks,relay,password,p=>Report("Tor bootstrap "+p+"%"),token);await tor.Wait(TimeSpan.FromSeconds(warp?120:60),token);
   using var client=engine.Client();client.Timeout=TimeSpan.FromSeconds(60);client.DefaultRequestHeaders.TryAddWithoutValidation("Accept-Encoding","identity");
   stage="Tor verification";using var check=JsonDocument.Parse(await client.GetStringAsync("https://check.torproject.org/api/ip",token));if(!check.RootElement.GetProperty("IsTor").GetBoolean())throw new IOException("Tor exit did not verify.");await client.GetStringAsync("https://example.com/",token);verified=true;double connection=watch.Elapsed.TotalSeconds;Report("Tor verified; measuring 8 MiB down / 512 KiB up");
   using var measurement=CancellationTokenSource.CreateLinkedTokenSource(token);measurement.CancelAfter(TimeSpan.FromSeconds(60));var sampleToken=measurement.Token;stage="HTTPS latency";var latency=new List<double>();for(int i=0;i<3;i++){var w=Stopwatch.StartNew();using var r=await client.GetAsync("https://speed.cloudflare.com/__down?bytes=0&kvpn="+Guid.NewGuid().ToString("N"),sampleToken);r.EnsureSuccessStatusCode();await r.Content.ReadAsByteArrayAsync(sampleToken);latency.Add(w.Elapsed.TotalMilliseconds);}latency.Sort();
   stage="Download";Report("Starting download");var downWatch=Stopwatch.StartNew();long bytes=0;using(var request=new HttpRequestMessage(HttpMethod.Get,"https://speed.cloudflare.com/__down?bytes=8388608&kvpn="+Guid.NewGuid().ToString("N")))using(var response=await client.SendAsync(request,HttpCompletionOption.ResponseHeadersRead,sampleToken)){
    response.EnsureSuccessStatusCode();using var stream=await response.Content.ReadAsStreamAsync(sampleToken);byte[] b=new byte[65536];int n;while((n=await stream.ReadAsync(b,sampleToken))>0){bytes+=n;if(bytes>8388608)throw new IOException("Unexpected download size.");}}
   if(bytes!=8388608)throw new IOException("Download ended early.");double down=bytes*8d/downWatch.Elapsed.TotalSeconds/1000000;Report("Download complete");
   stage="Upload";Report("Starting upload");byte[] upload=RandomNumberGenerator.GetBytes(524288);var upWatch=Stopwatch.StartNew();using(var content=new ByteArrayContent(upload)){content.Headers.ContentType=new("application/octet-stream");using var response=await client.PostAsync("https://speed.cloudflare.com/__up?bytes=524288",content,sampleToken);response.EnsureSuccessStatusCode();await response.Content.ReadAsByteArrayAsync(sampleToken);}
   double up=upload.Length*8d/upWatch.Elapsed.TotalSeconds/1000000;File.WriteAllText(file,JsonSerializer.Serialize(new{mode=warp?"Tor via WARP":"Direct Tor",verified=true,completed=true,connectionSeconds=connection,downloadMbps=down,uploadMbps=up,httpsLatencyMs=latency[1],downloadBytes=bytes,uploadBytes=upload.Length,systemTunnel=false}));Report("Complete");
  }catch(Exception error)when(error is IOException or HttpRequestException or TimeoutException or OperationCanceledException or System.Net.Sockets.SocketException){File.WriteAllText(file,JsonSerializer.Serialize(new{mode=warp?"Tor via WARP":"Direct Tor",verified,completed=false,stage,error=error is TimeoutException?"Tor bootstrap timed out":error.Message,seconds=watch.Elapsed.TotalSeconds,systemTunnel=false}));Report("Unavailable: "+error.GetType().Name);}
 }
}
