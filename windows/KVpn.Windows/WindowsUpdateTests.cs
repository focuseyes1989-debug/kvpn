using System.IO;
using System.IO.Compression;
using System.Text.Json;
namespace KVpn.Windows;
public static class WindowsUpdateTests {
    public static int Run(){
        int count=0;void Assert(bool value,string name){if(!value)throw new Exception("Updater check failed: "+name);count++;}
        string digest="sha256:"+new string('a',64);
        string Fixture(string tag="windows-v1.2.0",bool draft=false,bool prerelease=false,string? hash=null)=>JsonSerializer.Serialize(new{tag_name=tag,draft,prerelease,assets=new[]{new{name="K-VPN-Windows-1.2.0-x64.zip",browser_download_url="https://github.com/focuseyes1989-debug/kvpn/releases/download/"+tag+"/K-VPN-Windows-1.2.0-x64.zip",size=100,digest=hash??digest}}});
        WindowsRelease? Parse(string json){using var document=JsonDocument.Parse(json);return WindowsUpdater.ParseRelease(document.RootElement);}
        Assert(Parse(Fixture())?.Version==new Version(1,2,0),"stable Windows release");
        Assert(Parse(Fixture("v1.2.0"))==null,"Android channel excluded");
        Assert(Parse(Fixture(draft:true))==null,"draft excluded");Assert(Parse(Fixture(prerelease:true))==null,"prerelease excluded");Assert(Parse(Fixture(hash:"sha256:bad"))==null,"digest required");
        Assert(new Version(1,10,0)>new Version(1,9,0),"numeric versions");Assert(WindowsUpdater.CurrentVersion.Revision==-1,"installed version normalized");
        string name="K-VPN-Windows-1.2.0-x64.zip",good="https://github.com/focuseyes1989-debug/kvpn/releases/download/windows-v1.2.0/"+name;
        Assert(WindowsUpdater.ValidAsset(new Uri(good),"windows-v1.2.0",name),"official asset");
        foreach(string bad in new[]{good.Replace("https:","http:"),good.Replace("github.com","github.com.evil.example"),good.Replace("https://","https://user@"),good.Replace("github.com/","github.com:444/"),good+"?download=evil",good.Replace("focuseyes1989-debug/kvpn/","other/kvpn/")})Assert(!WindowsUpdater.ValidAsset(new Uri(bad),"windows-v1.2.0",name),"untrusted asset rejected");
        Assert(WindowsUpdater.RelativeEntry("package/engine/sing-box.exe")=="engine/sing-box.exe","nested allowed file");
        foreach(string path in new[]{"../K VPN.exe","package/../K VPN.exe","package/engine/../../K VPN.exe","C:/K VPN.exe","package\\K VPN.exe","package/unknown.exe","package/engine//sing-box.exe"}){bool rejected=false;try{WindowsUpdater.RelativeEntry(path);}catch(IOException){rejected=true;}Assert(rejected,"archive path rejected");}
        string root=Path.Combine(AppContext.BaseDirectory,"self-test-update-"+Guid.NewGuid().ToString("N"));Directory.CreateDirectory(root);
        string stage=Path.Combine(root,"stage"),target=Path.Combine(root,"target");Directory.CreateDirectory(stage);Directory.CreateDirectory(target);
        foreach(string relative in WindowsUpdater.Files){string next=Path.Combine(stage,relative),old=Path.Combine(target,relative);Directory.CreateDirectory(Path.GetDirectoryName(next)!);Directory.CreateDirectory(Path.GetDirectoryName(old)!);File.WriteAllText(next,"new "+relative);File.WriteAllText(old,"old "+relative);}
        File.WriteAllText(Path.Combine(target,"unmanaged.txt"),"keep");
        int copies=0;bool failed=false;try{UpdateInstaller.ReplaceFiles(stage,target,Path.Combine(root,"failed-backup"),(source,destination)=>{if(++copies==3)throw new IOException("Simulated locked file");File.Copy(source,destination,true);});}catch(IOException){failed=true;}
        Assert(failed,"installation failure surfaced");Assert(WindowsUpdater.Files.All(relative=>File.ReadAllText(Path.Combine(target,relative))=="old "+relative),"rollback restored every old file");Assert(File.ReadAllText(Path.Combine(target,"unmanaged.txt"))=="keep","unmanaged file preserved");
        UpdateInstaller.ReplaceFiles(stage,target,Path.Combine(root,"success-backup"));Assert(WindowsUpdater.Files.All(relative=>File.ReadAllText(Path.Combine(target,relative))=="new "+relative),"successful replacement");Assert(File.ReadAllText(Path.Combine(target,"unmanaged.txt"))=="keep","successful install preserves unmanaged file");
        string malformed=Path.Combine(root,"bad.zip");using(var zip=ZipFile.Open(malformed,ZipArchiveMode.Create)){using var writer=new StreamWriter(zip.CreateEntry("package/../outside.txt").Open());writer.Write("no");}
        bool unsafeRejected=false;try{WindowsUpdater.Extract(malformed,Path.Combine(root,"bad-stage"),new Version(1,2,0));}catch(IOException){unsafeRejected=true;}Assert(unsafeRejected&&!File.Exists(Path.Combine(root,"outside.txt")),"malformed archive writes nothing outside stage");
        return count;
    }
}
