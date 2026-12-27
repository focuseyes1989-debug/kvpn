using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.NetworkInformation;
using System.Security.AccessControl;
using System.Security.Cryptography;
using System.Security.Principal;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;
namespace KVpn.Windows;

public sealed record PsiphonProfile(string Entry,string Host,string Name,int[] Ports) {
    public static PsiphonProfile Parse(string input){
        try {
            if(input.Length>131072)throw new FormatException();string text=input.Trim(),name="Private Psiphon";
            if(text.StartsWith("psiphon://",StringComparison.Ordinal)){string b=text[10..].Replace('-','+').Replace('_','/');text=Encoding.UTF8.GetString(Convert.FromBase64String(b.PadRight((b.Length+3)/4*4,'=')));}
            if(text.StartsWith('{')){using var bundle=JsonDocument.Parse(text);text=bundle.RootElement.GetProperty("entry").GetString()!.Trim();if(bundle.RootElement.TryGetProperty("name",out var label))name=new string((label.GetString()??name).Where(c=>!char.IsControl(c)).Take(64).ToArray());}
            if(text.Length<40||text.Length>65536||text.Length%2!=0)throw new FormatException();
            string decoded=Encoding.UTF8.GetString(Convert.FromHexString(text));int start=decoded.IndexOf('{');if(start<0)throw new FormatException();
            using var document=JsonDocument.Parse(decoded[start..]);var root=document.RootElement;string host=root.GetProperty("ipAddress").GetString()!;
            if(!GateServer.IsPublicIp(host)||!IPAddress.TryParse(host,out var address)||address.AddressFamily!=System.Net.Sockets.AddressFamily.InterNetwork||!(decoded.StartsWith(host+" ",StringComparison.Ordinal)||decoded[..start].Trim()=="0 0 0 0"))throw new FormatException();
            if(string.IsNullOrEmpty(root.GetProperty("sshHostKey").GetString())||string.IsNullOrEmpty(root.GetProperty("sshPassword").GetString()))throw new FormatException();
            var ports=new List<int>();foreach(string field in new[]{"tlsOSSHPort","sshObfuscatedPort"})if(root.TryGetProperty(field,out var node)){int port=node.GetInt32();if(port>0&&port<=65535)ports.Add(port);}
            if(ports.Count==0)throw new FormatException();
            return new(text,host,string.IsNullOrWhiteSpace(name)?"Private Psiphon":name,ports.Distinct().ToArray());
        }catch(Exception error)when(error is FormatException or JsonException or InvalidOperationException or KeyNotFoundException or ArgumentException or NullReferenceException or OverflowException){throw new IOException("Use a valid private Psiphon profile supplied by your administrator.");}
    }
    public string Config(string directory,int socksPort){
        if(socksPort<1||socksPort>65535)throw new IOException("Invalid private proxy port.");
        return JsonSerializer.Serialize(new {DataRootDirectory=directory,TargetServerEntry=Entry,PropagationChannelId="0011223344556677",SponsorId="8899AABBCCDDEEFF",DisableRemoteServerListFetcher=true,TunnelPoolSize=1,EstablishTunnelTimeoutSeconds=35,LocalSocksProxyPort=socksPort,LocalHttpProxyPort=0,EmitDiagnosticNotices=false,EmitBytesTransferred=false,LimitTunnelProtocols=new[]{"TLS-OSSH","OSSH"}});
    }
}

public static class PsiphonRuntime {
    public const string Hash="1E211BDD7A584FAA9F9BAD345595ED57249E6B867D17BB5DA4C70A6F0E041DB4";
    public static string DataDirectory=>Path.Combine(ProfileVault.DirectoryPath,"psiphon-private");
    internal static void ProtectDirectory(string path){
        Directory.CreateDirectory(path);var security=new DirectorySecurity();security.SetAccessRuleProtection(true,false);
        var inherit=InheritanceFlags.ContainerInherit|InheritanceFlags.ObjectInherit;
        security.AddAccessRule(new FileSystemAccessRule(WindowsIdentity.GetCurrent().User!,FileSystemRights.FullControl,inherit,PropagationFlags.None,AccessControlType.Allow));
        security.AddAccessRule(new FileSystemAccessRule(new SecurityIdentifier(WellKnownSidType.LocalSystemSid,null),FileSystemRights.FullControl,inherit,PropagationFlags.None,AccessControlType.Allow));
        new DirectoryInfo(path).SetAccessControl(security);
    }
    public static string Ensure(){
        string folder=Path.Combine(ProfileVault.DirectoryPath,"psiphon-runtime",Hash[..12]);ProtectDirectory(folder);string path=Path.Combine(folder,"kvpn-psiphon.exe");
        bool Valid(){if(!File.Exists(path))return false;using var file=File.OpenRead(path);return Convert.ToHexString(SHA256.HashData(file))==Hash;}
        if(Valid())return path;string temporary=path+"."+Guid.NewGuid().ToString("N")+".tmp";
        try{using(var source=typeof(PsiphonRuntime).Assembly.GetManifestResourceStream("PsiphonRuntime.client.exe")??throw new IOException("Psiphon runtime is missing. Download the complete K VPN update."))using(var output=File.Create(temporary))source.CopyTo(output);
            using(var file=File.OpenRead(temporary))if(Convert.ToHexString(SHA256.HashData(file))!=Hash)throw new IOException("Psiphon runtime checksum mismatch.");File.Move(temporary,path,true);
        }finally{if(File.Exists(temporary))File.Delete(temporary);}return path;
    }
}

public static class PsiphonConfig {
    public static string Build(int localPort,int socksPort,bool tun,PsiphonProfile profile,string binary,bool managed=false){
        if(localPort==socksPort||socksPort<1||socksPort>65535)throw new IOException("Invalid Psiphon listener configuration.");
        var root=JsonNode.Parse(Profile.Parse(ProfileVault.Bootstrap(0)).EngineConfig(localPort,tun))!;root.AsObject().Remove("endpoints");
        root["route"]!["final"]="psiphon";root["route"]!["auto_detect_interface"]=tun;root["dns"]!["servers"]![0]!["detour"]="psiphon";root["dns"]!["strategy"]="ipv4_only";
        var outbound=new JsonObject{{"type","socks"},{"tag","psiphon"},{"server","127.0.0.1"},{"server_port",socksPort},{"version","5"},{"network","tcp"}};
        if(tun)outbound["bind_interface"]=NetworkInterface.GetAllNetworkInterfaces().First(n=>n.NetworkInterfaceType==NetworkInterfaceType.Loopback).Name;
        root["outbounds"]=new JsonArray(outbound,new JsonObject{{"type","direct"},{"tag","psiphon-transport"}});
        // Only this pinned child process connecting to the imported VPS ports bypasses the TUN.
        root["route"]!["rules"]=new JsonArray(
            new JsonObject{{"process_path",new JsonArray(JsonValue.Create(Path.GetFullPath(binary)))},{"ip_cidr",new JsonArray(profile.Host+"/32")},{"port",new JsonArray(profile.Ports.Select(p=>(JsonNode?)JsonValue.Create(p)).ToArray())},{"network","tcp"},{"outbound","psiphon-transport"}},
            new JsonObject{{"action","sniff"}},new JsonObject{{"protocol","dns"},{"action","hijack-dns"}},new JsonObject{{"network","udp"},{"action","reject"}});
        if(managed)root["route"]!["rules"]!.AsArray().RemoveAt(0);
        return root.ToJsonString();
    }
}

public sealed class PsiphonProcess:IDisposable {
    Process? process;IntPtr job;string? configPath;readonly TaskCompletionSource ready=new(TaskCreationOptions.RunContinuationsAsynchronously);
    public bool Alive=>process is {HasExited:false};public bool ConnectionLost {get;private set;}private bool connectedOnce;
    public async Task Start(PsiphonProfile profile,int socksPort,CancellationToken token,string? upstreamProxy=null){
        string binary=PsiphonRuntime.Ensure(),folder=PsiphonRuntime.DataDirectory+(upstreamProxy==null?"":"-managed");PsiphonRuntime.ProtectDirectory(folder);
        // Native data is owner-only. The durable imported profile remains DPAPI encrypted.
        configPath=Path.Combine(folder,"session-"+Guid.NewGuid().ToString("N")+".json");
        var config=JsonNode.Parse(profile.Config(folder,socksPort))!;if(upstreamProxy!=null){config["UpstreamProxyUrl"]=upstreamProxy;config["LimitTunnelProtocols"]=new JsonArray("OSSH");}await File.WriteAllTextAsync(configPath,config.ToJsonString(),token);
        var info=new ProcessStartInfo(binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,RedirectStandardError=true,WorkingDirectory=folder};info.ArgumentList.Add("-config");info.ArgumentList.Add(configPath);
        process=new Process{StartInfo=info,EnableRaisingEvents=true};
        process.ErrorDataReceived+=(_,e)=>{if(e.Data==null||e.Data.Length>65536)return;try{using var notice=JsonDocument.Parse(e.Data);var n=notice.RootElement;if(n.GetProperty("noticeType").GetString()=="Tunnels"){if(n.GetProperty("data").GetProperty("count").GetInt32()>0){connectedOnce=true;ready.TrySetResult();}else if(connectedOnce)ConnectionLost=true;}}catch(JsonException){}catch(KeyNotFoundException){}catch(InvalidOperationException){}};
        process.OutputDataReceived+=(_,_)=>{};process.Exited+=(_,_)=>ready.TrySetException(new IOException("Private Psiphon stopped. Check the profile or try another VPN mode."));
        if(!process.Start())throw new IOException("Could not start private Psiphon.");job=Job.Create(process);process.BeginOutputReadLine();process.BeginErrorReadLine();
        try{await ready.Task.WaitAsync(TimeSpan.FromSeconds(45),token);}finally{DeleteConfig();}
    }
    void DeleteConfig(){if(configPath!=null){try{File.Delete(configPath);}catch(IOException){}catch(UnauthorizedAccessException){}configPath=null;}}
    public void Dispose(){var p=process;process=null;if(p!=null){try{if(!p.HasExited){p.Kill(true);p.WaitForExit(5000);}}catch(InvalidOperationException){}finally{p.Dispose();}}if(job!=IntPtr.Zero){Job.CloseHandle(job);job=IntPtr.Zero;}DeleteConfig();}
}
