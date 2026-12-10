using System.Diagnostics;
using System.IO;
using System.Text.Json;
namespace KVpn.Windows;
public static class UpdateInstaller {
    public static void ReplaceFiles(string stage,string target,string backup,Action<string,string>? copy=null){
        WindowsUpdater.RejectReparse(target);WindowsUpdater.RejectReparse(stage);Directory.CreateDirectory(backup);
        copy??=(source,destination)=>File.Copy(source,destination,true);
        var existed=new HashSet<string>();var changed=new List<string>();var temporaryFiles=new List<string>();
        foreach(string relative in WindowsUpdater.Files){string destination=Path.Combine(target,relative);WindowsUpdater.RejectReparse(Path.GetDirectoryName(destination)!);if(File.Exists(destination)){if((File.GetAttributes(destination)&FileAttributes.ReparsePoint)!=0)throw new IOException("Redirected installed file.");string saved=Path.Combine(backup,relative);Directory.CreateDirectory(Path.GetDirectoryName(saved)!);File.Copy(destination,saved,false);existed.Add(relative);}}
        try{
            foreach(string relative in WindowsUpdater.Files.OrderBy(f=>f=="K VPN.exe"?1:0)){
                string destination=Path.Combine(target,relative);Directory.CreateDirectory(Path.GetDirectoryName(destination)!);
                string temporary=destination+".kvpn-new-"+Guid.NewGuid().ToString("N");temporaryFiles.Add(temporary);copy(Path.Combine(stage,relative),temporary);File.Move(temporary,destination,true);changed.Add(relative);
            }
        }catch(Exception installationError){
            var rollbackErrors=new List<Exception>();
            foreach(string temporary in temporaryFiles)try{if(File.Exists(temporary))File.Delete(temporary);}catch(Exception error){rollbackErrors.Add(error);}
            foreach(string relative in changed.AsEnumerable().Reverse()){
                try{string destination=Path.Combine(target,relative);if(existed.Contains(relative))File.Copy(Path.Combine(backup,relative),destination,true);else if(File.Exists(destination))File.Delete(destination);}catch(Exception error){rollbackErrors.Add(error);}
            }
            if(rollbackErrors.Count>0)throw new AggregateException("Automatic rollback could not finish. The backup was kept.",new[]{installationError}.Concat(rollbackErrors));
            throw;
        }
    }
    public static async Task Apply(string planPath){
        string cache=WindowsUpdater.CachePath(Path.GetDirectoryName(Path.GetFullPath(planPath))!);
        if(Path.GetFileName(planPath)!="plan.json")throw new IOException("Invalid update plan.");
        var plan=JsonSerializer.Deserialize<UpdatePlan>(File.ReadAllText(planPath))??throw new IOException("Invalid update plan.");
        if(!string.Equals(cache,Path.GetFullPath(plan.CacheDirectory),StringComparison.OrdinalIgnoreCase))throw new IOException("Update cache changed.");
        using var parent=Process.GetProcessById(plan.ParentPid);
        string original=parent.MainModule?.FileName??throw new IOException("The original app is unavailable.");
        if(!string.Equals(Path.GetFullPath(original),Path.GetFullPath(plan.ParentExe),StringComparison.OrdinalIgnoreCase)||parent.StartTime.ToUniversalTime().Ticks!=plan.ParentStarted)throw new IOException("Original app does not match update plan.");
        if(WindowsUpdater.FileHash(original)!=plan.ParentHash||WindowsUpdater.FileHash(Environment.ProcessPath!)!=plan.ParentHash||FileVersionInfo.GetVersionInfo(original).ProductName!="K VPN")throw new IOException("Updater identity changed.");
        string target=Path.GetDirectoryName(original)!;WindowsUpdater.RejectReparse(target);
        // Check the published digest again inside the helper, independent of the mutable local plan.
        var release=await WindowsUpdater.ByTag(plan.Tag,CancellationToken.None);
        if(release.Version<=WindowsUpdater.CurrentVersion||WindowsUpdater.FileHash(Path.Combine(cache,"update.zip"))!=release.Sha256)throw new IOException("Update is not a verified newer Windows release.");
        string verifiedStage=Path.Combine(cache,"verified-stage");WindowsUpdater.Extract(Path.Combine(cache,"update.zip"),verifiedStage,release.Version);
        File.WriteAllText(Path.Combine(cache,"ready"),"ready");
        using(var timeout=new CancellationTokenSource(TimeSpan.FromSeconds(45)))await parent.WaitForExitAsync(timeout.Token);
        if(!File.Exists(Path.Combine(cache,"apply-approved")))throw new IOException("The app did not approve closing for installation.");
        try{
            ReplaceFiles(verifiedStage,target,Path.Combine(cache,"backup"));
            File.WriteAllText(Path.Combine(cache,"result.txt"),"Updated to "+release.Version.ToString(3));
        }catch(Exception error){
            File.WriteAllText(Path.Combine(cache,"result.txt"),error is AggregateException?"Installation and rollback could not finish. The backup is available in this folder.":"Installation failed; previous files were restored.");
            Launch(original,false);throw;
        }
        Launch(original,true);
    }
    private static void Launch(string app,bool updated){var info=new ProcessStartInfo(app){UseShellExecute=false,WorkingDirectory=Path.GetDirectoryName(app)!};if(updated)info.ArgumentList.Add("--updated");Process.Start(info);}
}
