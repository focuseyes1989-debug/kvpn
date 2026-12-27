using System.Diagnostics;
using System.IO;
using System.Text.Json;
namespace KVpn.Windows;
public static class SelfTests {
    private static void Check(bool condition,string message){if(!condition)throw new Exception(message);}
    public static void Run(){
        Engine.CheckBinary();int count=0;
        for(int i=0;i<4;i++){
            string source=ProfileVault.Bootstrap(i);var profile=Profile.Parse(source);Check(profile.Reserved.Length==3,"Reserved bytes");count++;
            foreach(bool tun in new[]{false,true}){
                string config=profile.EngineConfig(38273,tun);using var document=JsonDocument.Parse(config);
                Check(document.RootElement.GetProperty("endpoints")[0].GetProperty("private_key").GetString()==profile.PrivateKey,"Key retained in memory config");
                Check(document.RootElement.GetProperty("route").GetProperty("final").GetString()=="warp","No direct final route");
                var info=new ProcessStartInfo(Engine.Binary){UseShellExecute=false,CreateNoWindow=true,RedirectStandardInput=true,RedirectStandardOutput=true,RedirectStandardError=true};info.ArgumentList.Add("check");info.ArgumentList.Add("-c");info.ArgumentList.Add("stdin");
                using var process=Process.Start(info)!;process.StandardInput.Write(config);process.StandardInput.Close();string errors=process.StandardError.ReadToEnd();process.WaitForExit();Check(process.ExitCode==0,"sing-box rejected "+(tun?"TUN":"setup")+" configuration: "+errors.Replace(profile.PrivateKey,"[redacted]"));count++;
            }
        }
        foreach(string bad in new[]{"[Interface]\nPrivateKey = x","garbage",ProfileVault.Bootstrap(0).Replace("Reserved =", "Reserved = 999,")}){try{Profile.Parse(bad);throw new Exception("Invalid profile accepted");}catch(Exception error)when(error is FormatException or OverflowException){count++;}}
        var vault=new ProfileVault();string slot="self-test-"+Guid.NewGuid().ToString("N");string path=Path.Combine(ProfileVault.DirectoryPath,slot+".bin");var original=Profile.Parse(ProfileVault.Bootstrap(0));
        try{vault.Save(slot,original);Check(vault.Load(slot).PrivateKey==original.PrivateKey,"DPAPI round trip");Check(!System.Text.Encoding.UTF8.GetString(File.ReadAllBytes(path)).Contains(original.PrivateKey),"Profile is not plaintext");count+=2;}finally{if(File.Exists(path))File.Delete(path);}
        using(var engine=new Engine()){engine.Start(original,false,CancellationToken.None).GetAwaiter().GetResult();Check(engine.Alive,"Setup engine runs without TUN");engine.Stop();Check(!engine.Alive,"Owned engine cleanup");count+=2;}
        count+=WindowsUpdateTests.Run();count+=GateTests.Run();count+=GateQualityTests.Run();count+=ProxyTests.Run();count+=TorTests.Run();count+=PsiphonTests.Run();count+=DnsOnlyTests.Run();count+=WarpRouteTests.Run();count+=AutoFallbackTests.Run();count+=WarpFirstSetupTests.Run();count+=ConnectionUiTests.Run();count+=PrivateOpenVpnTests.Run();count+=ManagedUdpTests.Run();count+=VipTests.Run();count+=LightwayTests.Run();count+=ManagedLightwayTests.Run();
        string? package=Environment.GetEnvironmentVariable("KVPN_TEST_PACKAGE");if(!string.IsNullOrEmpty(package)){WindowsUpdater.Extract(package,Path.Combine(AppContext.BaseDirectory,"self-test-package-"+Guid.NewGuid().ToString("N")),WindowsUpdater.CurrentVersion);count++;}
        File.WriteAllText(Path.Combine(AppContext.BaseDirectory,"self-test-results.txt"),count+" checks passed: config schemas, profile validation, DPAPI, engine cleanup, Free VPN quality selection and Windows update selection/security/rollback.");
    }
}
