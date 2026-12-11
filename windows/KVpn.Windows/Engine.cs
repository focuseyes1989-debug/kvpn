using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Text.Json;
namespace KVpn.Windows;
public sealed class Engine:IDisposable {
    public const string ExpectedHash="3D017D140F8036ABBADB1D66DA82511A79DB26312E46B2DF03F19EC89F5CEC1F";
    public static string Binary=>Path.Combine(AppContext.BaseDirectory,"engine","sing-box.exe");
    private Process? process;private IntPtr job;
    public int Port {get;private set;}
    public bool NetworkAccessDenied {get;private set;}
    public string FailureCode {get;private set;}="none";
    public bool Alive=>process is {HasExited:false};
    public static void CheckBinary(){if(!File.Exists(Binary))throw new IOException("VPN engine is missing. Download K VPN again.");using var file=File.OpenRead(Binary);if(Convert.ToHexString(SHA256.HashData(file))!=ExpectedHash)throw new IOException("VPN engine changed. Download K VPN again.");}
    public Task Start(Profile profile,bool tun,CancellationToken token)=>StartConfig(port=>profile.EngineConfig(port,tun),token);
    public async Task StartConfig(Func<int,string> config,CancellationToken token){
        Stop();NetworkAccessDenied=false;FailureCode="none";CheckBinary();var listener=new TcpListener(IPAddress.Loopback,0);listener.Start();Port=((IPEndPoint)listener.LocalEndpoint).Port;listener.Stop();
        var info=new ProcessStartInfo(Binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardInput=true,RedirectStandardOutput=true,RedirectStandardError=true,WorkingDirectory=Path.GetDirectoryName(Binary)!};
        info.ArgumentList.Add("run");info.ArgumentList.Add("-c");info.ArgumentList.Add("stdin");info.ArgumentList.Add("--disable-color");
        process=Process.Start(info)??throw new IOException("Could not start VPN engine.");
        job=Job.Create(process);
        process.OutputDataReceived+=(_,_)=>{};process.ErrorDataReceived+=(_,e)=>{if(e.Data?.Contains("forbidden by its access permissions",StringComparison.OrdinalIgnoreCase)==true){NetworkAccessDenied=true;FailureCode="network-access-denied";}if(e.Data?.Contains("authentication failed",StringComparison.OrdinalIgnoreCase)==true)FailureCode="authentication-failed";};process.BeginOutputReadLine();process.BeginErrorReadLine();
        await process.StandardInput.WriteAsync(config(Port));process.StandardInput.Close();
        for(int i=0;i<35;i++){token.ThrowIfCancellationRequested();if(process.HasExited)throw new IOException("VPN engine could not start. Check for another VPN or missing Windows TUN support.");try{using var socket=new TcpClient();await socket.ConnectAsync(IPAddress.Loopback,Port,token);return;}catch(SocketException){}await Task.Delay(100,token);}
        throw new IOException("VPN engine startup timed out.");
    }
    public HttpClient Client(bool throughProxy=true)=>new(new HttpClientHandler{UseProxy=throughProxy,Proxy=throughProxy?new WebProxy("http://127.0.0.1:"+Port):null}){Timeout=TimeSpan.FromSeconds(8)};
    public async Task<bool> Verify(CancellationToken token,bool throughProxy=true){try{using var client=Client(throughProxy);string s=await client.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",token);return s.Split('\n').Any(x=>x.Trim() is "warp=on" or "warp=plus");}catch(OperationCanceledException)when(!token.IsCancellationRequested){return false;}catch(HttpRequestException){return false;}}
    public async Task<Profile> Register(string endpoint,CancellationToken token){
        var info=new ProcessStartInfo(Binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,RedirectStandardError=true};info.ArgumentList.Add("generate");info.ArgumentList.Add("wg-keypair");
        using var keys=Process.Start(info)!;string text=await keys.StandardOutput.ReadToEndAsync(token);await keys.WaitForExitAsync(token);
        string Find(string name)=>text.Split('\n').Single(x=>x.StartsWith(name,StringComparison.OrdinalIgnoreCase)).Split(':',2)[1].Trim();
        string priv=Find("PrivateKey"),pub=Find("PublicKey");Profile.Key(priv);Profile.Key(pub);
        using var client=Client();client.Timeout=TimeSpan.FromSeconds(25);
        using var request=new HttpRequestMessage(HttpMethod.Post,"https://api.cloudflareclient.com/v0a5641/reg");
        request.Headers.TryAddWithoutValidation("User-Agent","1.1.1.1/6.38.9-5641 (Android 16.0.0)");request.Headers.TryAddWithoutValidation("CF-Client-Version","a-6.38.9-5641");
        request.Content=new StringContent(JsonSerializer.Serialize(new{key=pub,install_id="",fcm_token="",serial_number="",locale="en_US",model="K VPN Windows",type="Android",key_type="curve25519",tunnel_type="wireguard",os_version="16.0.0",tos=DateTime.UtcNow.ToString("yyyy-MM-ddTHH:mm:ss.fffZ",System.Globalization.CultureInfo.InvariantCulture)}),System.Text.Encoding.UTF8,"application/json");
        using var response=await client.SendAsync(request,token);if(!response.IsSuccessStatusCode){string detail="";try{using var problem=JsonDocument.Parse(await response.Content.ReadAsStringAsync(token));if(problem.RootElement.TryGetProperty("errors",out var errors)&&errors.ValueKind==JsonValueKind.Array)foreach(var error in errors.EnumerateArray()){if(error.TryGetProperty("message",out var m)){detail=System.Text.RegularExpressions.Regex.Replace(m.GetString()??"","[A-Za-z0-9+/]{32,}={0,2}","[redacted]");if(detail.Length>160)detail=detail[..160];break;}}}catch(JsonException){}throw new IOException("WARP registration returned HTTP "+(int)response.StatusCode+". "+detail);}using var json=JsonDocument.Parse(await response.Content.ReadAsStringAsync(token));
        var root=json.RootElement;if(root.TryGetProperty("result",out var nested))root=nested;var config=root.GetProperty("config");var addresses=config.GetProperty("interface").GetProperty("addresses");var peer=config.GetProperty("peers")[0];
        byte[] reserved=Convert.FromBase64String(config.GetProperty("client_id").GetString()!);if(reserved.Length!=3)throw new IOException("Invalid setup response.");
        string publicKey=peer.GetProperty("public_key").GetString()!;Profile.Key(publicKey);
        var addrs=new List<string>{addresses.GetProperty("v4").GetString()+"/32"};if(addresses.TryGetProperty("v6",out var v6)&&!string.IsNullOrEmpty(v6.GetString()))addrs.Add(v6.GetString()+"/128");
        return new Profile(priv,publicKey,addrs.ToArray(),reserved.Select(x=>(int)x).ToArray(),endpoint);
    }
    public void Stop(){if(process!=null){try{if(!process.HasExited){process.Kill(true);process.WaitForExit(5000);}}catch(InvalidOperationException){}finally{process.Dispose();process=null;}}if(job!=IntPtr.Zero){Job.CloseHandle(job);job=IntPtr.Zero;}}
    public void Dispose()=>Stop();
}
internal static class Job {
    [StructLayout(LayoutKind.Sequential)]struct Basic {public long A,B;public uint Flags;public UIntPtr C,D;public uint E;public UIntPtr F;public uint G,H;}
    [StructLayout(LayoutKind.Sequential)]struct Io {public ulong A,B,C,D,E,F;}
    [StructLayout(LayoutKind.Sequential)]struct Limits {public Basic Basic;public Io Io;public UIntPtr A,B,C,D;}
    [DllImport("kernel32.dll",CharSet=CharSet.Unicode)]static extern IntPtr CreateJobObject(IntPtr attributes,string? name);
    [DllImport("kernel32.dll")]static extern bool SetInformationJobObject(IntPtr job,int info,ref Limits data,uint length);
    [DllImport("kernel32.dll")]static extern bool AssignProcessToJobObject(IntPtr job,IntPtr process);
    [DllImport("kernel32.dll")]public static extern bool CloseHandle(IntPtr handle);
    public static IntPtr Create(Process process){IntPtr job=CreateJobObject(IntPtr.Zero,null);var limits=new Limits{Basic=new Basic{Flags=0x2000}};if(job==IntPtr.Zero||!SetInformationJobObject(job,9,ref limits,(uint)Marshal.SizeOf<Limits>())||!AssignProcessToJobObject(job,process.Handle)){if(job!=IntPtr.Zero)CloseHandle(job);process.Kill(true);throw new IOException("Could not attach VPN process cleanup guard.");}return job;}
}
