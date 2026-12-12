using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Text.RegularExpressions;
namespace KVpn.Windows;

public static class TorRuntime {
    public const string Version="0.4.9.18";
    public static string Ensure(){
        string root=Path.Combine(ProfileVault.DirectoryPath,"tor-runtime",Version);Directory.CreateDirectory(root);
        var assembly=typeof(TorRuntime).Assembly;
        using var manifest=assembly.GetManifestResourceStream("TorRuntime.manifest.json")??throw new IOException("Tor runtime is missing. Download the complete K VPN update.");
        var files=JsonSerializer.Deserialize<Dictionary<string,string>>(manifest)??throw new IOException("Invalid Tor runtime manifest.");
        if(!files.ContainsKey("tor.exe")||files.Count>12)throw new IOException("Invalid Tor runtime manifest.");
        foreach(var pair in files){
            if(!Regex.IsMatch(pair.Key,@"\A[A-Za-z0-9_.-]+\.(exe|dll)\z")||!Regex.IsMatch(pair.Value,@"\A[A-Fa-f0-9]{64}\z"))throw new IOException("Invalid Tor runtime manifest.");
            string path=Path.Combine(root,pair.Key);
            bool Valid(){if(!File.Exists(path))return false;using var f=File.OpenRead(path);return Convert.ToHexString(SHA256.HashData(f)).Equals(pair.Value,StringComparison.OrdinalIgnoreCase);}
            if(Valid())continue;
            string temp=path+Guid.NewGuid().ToString("N")+".tmp";
            try{using(var source=assembly.GetManifestResourceStream("TorRuntime."+pair.Key)??throw new IOException("Tor runtime is incomplete."))using(var output=File.Create(temp))source.CopyTo(output);using(var file=File.OpenRead(temp))if(!Convert.ToHexString(SHA256.HashData(file)).Equals(pair.Value,StringComparison.OrdinalIgnoreCase))throw new IOException("Tor runtime checksum mismatch.");File.Move(temp,path,true);}
            finally{if(File.Exists(temp))File.Delete(temp);}
        }
        return Path.Combine(root,"tor.exe");
    }
    public static int ReservePort(){var listener=new TcpListener(IPAddress.Loopback,0);listener.Start();int port=((IPEndPoint)listener.LocalEndpoint).Port;listener.Stop();return port;}
}

public static class TorConfig {
    public static string Build(int appPort,int torPort,int relayPort,string password,bool tun,Profile? transport){
        if(new[]{appPort,torPort,relayPort}.Any(p=>p<1||p>65535)||new[]{appPort,torPort,relayPort}.Distinct().Count()!=3||password.Length<16)throw new IOException("Invalid Tor listener configuration.");
        var root=JsonNode.Parse(Profile.Parse(ProfileVault.Bootstrap(0)).EngineConfig(appPort,tun))!;
        root.AsObject().Remove("endpoints");root["log"]=new JsonObject{{"level","warn"}};
        root["route"]!["auto_detect_interface"]=tun;root["route"]!["final"]="tor";root["dns"]!["servers"]![0]!["detour"]="tor";root["dns"]!["strategy"]="ipv4_only";
        var tor=new JsonObject{{"type","socks"},{"tag","tor"},{"server","127.0.0.1"},{"server_port",torPort},{"version","5"},{"network","tcp"}};
        // The Tor SOCKS socket stays on loopback even while system routes change.
        if(tun)tor["bind_interface"]=NetworkInterface.GetAllNetworkInterfaces().First(n=>n.NetworkInterfaceType==NetworkInterfaceType.Loopback).Name;
        root["outbounds"]=new JsonArray(tor,new JsonObject{{"type","direct"},{"tag","tor-direct"}});
        root["inbounds"]!.AsArray().Add(new JsonObject{{"type","mixed"},{"tag","tor-relay"},{"listen","127.0.0.1"},{"listen_port",relayPort},{"users",new JsonArray(new JsonObject{{"username","kvpn"},{"password",password}})}});
        if(transport!=null)root["endpoints"]=JsonNode.Parse(transport.EngineConfig(appPort,false))!["endpoints"]!.DeepClone();
        root["route"]!["rules"]=new JsonArray(
            new JsonObject{{"inbound",new JsonArray("tor-relay")},{"outbound",transport==null?"tor-direct":"warp"}},
            new JsonObject{{"action","sniff"}},new JsonObject{{"protocol","dns"},{"action","hijack-dns"}},new JsonObject{{"network","udp"},{"action","reject"}});
        return root.ToJsonString();
    }
}

public sealed class TorProcess:IDisposable {
    Process? process;IntPtr job;
    readonly TaskCompletionSource ready=new(TaskCreationOptions.RunContinuationsAsynchronously);
    public bool Alive=>process is {HasExited:false};
    public async Task Start(int socksPort,int relayPort,string password,Action<int> progress,CancellationToken token){
        string binary=TorRuntime.Ensure(),data=Path.Combine(ProfileVault.DirectoryPath,"tor-data");Directory.CreateDirectory(data);
        var info=new ProcessStartInfo(binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardInput=true,RedirectStandardOutput=true,RedirectStandardError=true,WorkingDirectory=Path.GetDirectoryName(binary)!};
        info.ArgumentList.Add("--defaults-torrc");info.ArgumentList.Add("NUL");info.ArgumentList.Add("-f");info.ArgumentList.Add("-");
        process=new Process{StartInfo=info,EnableRaisingEvents=true};
        process.OutputDataReceived+=(_,e)=>{if(e.Data==null)return;var m=Regex.Match(e.Data,@"Bootstrapped (\d{1,3})%");if(m.Success){int percent=int.Parse(m.Groups[1].Value);progress(percent);if(percent==100)ready.TrySetResult();}};
        process.ErrorDataReceived+=(_,_)=>{};
        process.Exited+=(_,_)=>ready.TrySetException(new IOException("Tor stopped before connecting. Try another VPN mode."));
        if(!process.Start())throw new IOException("Tor could not start.");job=Job.Create(process);process.BeginOutputReadLine();process.BeginErrorReadLine();
        string path=data.Replace('\\','/');if(path.Contains('"')||path.Any(char.IsControl))throw new IOException("Invalid Tor data directory.");
        await process.StandardInput.WriteAsync($"ClientOnly 1\nDataDirectory \"{path}\"\nSocksPort 127.0.0.1:{socksPort} IsolateSOCKSAuth\nSocksPolicy accept 127.0.0.1\nSocksPolicy reject *\nClientUseIPv6 0\nSocks5Proxy 127.0.0.1:{relayPort}\nSocks5ProxyUsername kvpn\nSocks5ProxyPassword {password}\nSafeLogging 1\nLog notice stdout\n".AsMemory(),token);process.StandardInput.Close();
    }
    public Task Wait(TimeSpan timeout,CancellationToken token)=>ready.Task.WaitAsync(timeout,token);
    public void Dispose(){var p=process;process=null;if(p!=null){try{if(!p.HasExited){p.Kill(true);p.WaitForExit(5000);}}catch(InvalidOperationException){}finally{p.Dispose();}}if(job!=IntPtr.Zero){Job.CloseHandle(job);job=IntPtr.Zero;}}
}
