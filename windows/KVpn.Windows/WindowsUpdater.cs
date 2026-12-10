using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net.Http;
using System.Security.Cryptography;
using System.Text.Json;
using System.Text.RegularExpressions;
namespace KVpn.Windows;

public sealed record WindowsRelease(string Tag,Version Version,string AssetName,Uri Download,long Size,string Sha256);
public sealed record UpdatePlan(int ParentPid,long ParentStarted,string ParentExe,string ParentHash,string Tag,string CacheDirectory);
public static class WindowsUpdater {
    public const string Repository="focuseyes1989-debug/kvpn";
    public const long MaximumArchive=256*1024*1024,MaximumExpanded=512*1024*1024;
    public static Version CurrentVersion {get {var version=typeof(App).Assembly.GetName().Version!;return new(version.Major,version.Minor,version.Build);}}
    public static string DisplayVersion=>CurrentVersion.ToString(3);
    public static string UpdatesRoot=>Path.Combine(ProfileVault.DirectoryPath,"updates");
    public static readonly string[] Files={"K VPN.exe","engine/sing-box.exe","engine/LICENSE.txt","README.txt","THIRD-PARTY.txt","GPL-3.0.txt","DOTNET-LICENSE.txt","DOTNET-NOTICES.txt"};
    private static HttpClient Client(){var client=new HttpClient{Timeout=TimeSpan.FromMinutes(12)};client.DefaultRequestHeaders.UserAgent.ParseAdd("KVPN-Windows/"+DisplayVersion);client.DefaultRequestHeaders.Accept.ParseAdd("application/vnd.github+json");return client;}
    public static bool ValidAsset(Uri uri,string tag,string name)=>uri.Scheme=="https"&&uri.Host=="github.com"&&uri.IsDefaultPort&&string.IsNullOrEmpty(uri.UserInfo)&&string.IsNullOrEmpty(uri.Query)&&string.IsNullOrEmpty(uri.Fragment)&&uri.AbsolutePath==$"/{Repository}/releases/download/{tag}/{name}";
    public static WindowsRelease? ParseRelease(JsonElement release){
        if(release.GetProperty("draft").GetBoolean()||release.GetProperty("prerelease").GetBoolean())return null;
        string tag=release.GetProperty("tag_name").GetString()??"";
        if(!Regex.IsMatch(tag,@"^windows-v\d+\.\d+\.\d+$")||!Version.TryParse(tag[9..],out var version))return null;
        string name=$"K-VPN-Windows-{version.ToString(3)}-x64.zip";
        foreach(var asset in release.GetProperty("assets").EnumerateArray()){
            if(asset.GetProperty("name").GetString()!=name)continue;
            if(!Uri.TryCreate(asset.GetProperty("browser_download_url").GetString(),UriKind.Absolute,out var uri)||!ValidAsset(uri,tag,name))return null;
            string digest=asset.TryGetProperty("digest",out var hash)?hash.GetString()??"":"";
            long size=asset.GetProperty("size").GetInt64();
            if(size<1||size>MaximumArchive||!Regex.IsMatch(digest,@"^sha256:[0-9a-fA-F]{64}$"))return null;
            return new(tag,version,name,uri,size,digest[7..].ToLowerInvariant());
        }
        return null;
    }
    public static async Task<WindowsRelease?> Latest(CancellationToken token){
        using var client=Client();using var timeout=CancellationTokenSource.CreateLinkedTokenSource(token);timeout.CancelAfter(TimeSpan.FromSeconds(20));
        for(int page=1;page<=10;page++){
            using var response=await client.GetAsync($"https://api.github.com/repos/{Repository}/releases?per_page=100&page={page}",timeout.Token);response.EnsureSuccessStatusCode();
            await response.Content.LoadIntoBufferAsync(2*1024*1024);using var json=JsonDocument.Parse(await response.Content.ReadAsStringAsync(timeout.Token));
            var release=json.RootElement.EnumerateArray().Select(ParseRelease).Where(r=>r!=null).OrderByDescending(r=>r!.Version).FirstOrDefault();
            if(release!=null)return release;if(json.RootElement.GetArrayLength()<100)return null;
        }
        throw new IOException("Could not determine the latest Windows release.");
    }
    public static async Task<WindowsRelease> ByTag(string tag,CancellationToken token){
        if(!Regex.IsMatch(tag,@"^windows-v\d+\.\d+\.\d+$"))throw new IOException("Invalid Windows release.");
        using var client=Client();using var timeout=CancellationTokenSource.CreateLinkedTokenSource(token);timeout.CancelAfter(TimeSpan.FromSeconds(20));
        using var response=await client.GetAsync($"https://api.github.com/repos/{Repository}/releases/tags/{tag}",timeout.Token);response.EnsureSuccessStatusCode();using var json=JsonDocument.Parse(await response.Content.ReadAsStringAsync(timeout.Token));return ParseRelease(json.RootElement)??throw new IOException("This Windows release is not available for verified installation.");
    }
    public static string CachePath(string directory){
        string full=Path.GetFullPath(directory),root=Path.GetFullPath(UpdatesRoot);
        if(!string.Equals(Path.GetDirectoryName(full),root,StringComparison.OrdinalIgnoreCase)||!Guid.TryParseExact(Path.GetFileName(full),"N",out _))throw new IOException("Invalid update cache.");
        RejectReparse(full);return full;
    }
    public static void RejectReparse(string path){for(var entry=new DirectoryInfo(Path.GetFullPath(path));entry!=null;entry=entry.Parent)if(entry.Exists&&(entry.Attributes&FileAttributes.ReparsePoint)!=0)throw new IOException("Updates cannot use redirected folders.");}
    public static string FileHash(string path){using var file=File.OpenRead(path);return Convert.ToHexString(SHA256.HashData(file)).ToLowerInvariant();}
    public static async Task<string> Download(WindowsRelease release,IProgress<int> progress,CancellationToken token){
        if(!ValidAsset(release.Download,release.Tag,release.AssetName))throw new IOException("Invalid update source.");
        using var timeout=CancellationTokenSource.CreateLinkedTokenSource(token);timeout.CancelAfter(TimeSpan.FromMinutes(12));token=timeout.Token;
        string cache=Path.Combine(UpdatesRoot,Guid.NewGuid().ToString("N"));Directory.CreateDirectory(cache);CachePath(cache);
        using var client=Client();using var response=await client.GetAsync(release.Download,HttpCompletionOption.ResponseHeadersRead,token);response.EnsureSuccessStatusCode();
        var uri=response.RequestMessage!.RequestUri!;
        if(uri.Scheme!="https"||!(uri.Host is "github.com" or "release-assets.githubusercontent.com" or "objects.githubusercontent.com" or "github-releases.githubusercontent.com"))throw new IOException("Unexpected download redirect.");
        if(response.Content.Headers.ContentLength is long length&&length!=release.Size)throw new IOException("Update download size changed.");
        string zip=Path.Combine(cache,"update.zip");
        using(var output=new FileStream(zip,FileMode.CreateNew,FileAccess.Write,FileShare.None,65536,true))using(var input=await response.Content.ReadAsStreamAsync(token)){
            byte[] buffer=new byte[65536];long total=0;int read;
            while((read=await input.ReadAsync(buffer,token))!=0){total+=read;if(total>release.Size||total>MaximumArchive)throw new IOException("Update is too large.");await output.WriteAsync(buffer.AsMemory(0,read),token);progress.Report((int)(total*100/release.Size));}
            if(total!=release.Size)throw new IOException("The update download is incomplete.");
        }
        if(FileHash(zip)!=release.Sha256)throw new IOException("Update SHA-256 verification failed.");
        await Task.Run(()=>Extract(zip,Path.Combine(cache,"stage"),release.Version),token);
        return cache;
    }
    public static string RelativeEntry(string entry){
        if(entry.Contains('\\')||entry.StartsWith('/')||entry.Contains(':'))throw new IOException("Unsafe update archive path.");
        var parts=entry.Split('/');if(parts.Length<2||parts.Any(p=>p is "" or "." or ".."))throw new IOException("Unsafe update archive path.");
        string relative=string.Join('/',parts.Skip(1));if(!Files.Contains(relative,StringComparer.Ordinal))throw new IOException("Unexpected file in update archive: "+relative);return relative;
    }
    public static void Extract(string zip,string stage,Version expected){
        if(Directory.Exists(stage))throw new IOException("Update staging folder already exists.");Directory.CreateDirectory(stage);
        using var archive=ZipFile.OpenRead(zip);var seen=new HashSet<string>(StringComparer.OrdinalIgnoreCase);long total=0;string? root=null;
        foreach(var entry in archive.Entries){
            if(entry.FullName.EndsWith('/'))continue;
            string relative=RelativeEntry(entry.FullName);string folder=entry.FullName.Split('/')[0];root??=folder;if(root!=folder)throw new IOException("Multiple update roots.");
            if(!seen.Add(relative)||((entry.ExternalAttributes>>16)&0xF000)==0xA000)throw new IOException("Duplicate or redirected update file.");
            total+=entry.Length;if(total>MaximumExpanded||entry.Length<0)throw new IOException("Expanded update is too large.");
            string path=Path.Combine(stage,relative);Directory.CreateDirectory(Path.GetDirectoryName(path)!);entry.ExtractToFile(path,false);
        }
        if(seen.Count!=Files.Length||Files.Any(f=>!seen.Contains(f)))throw new IOException("The update package is missing required files.");
        var info=FileVersionInfo.GetVersionInfo(Path.Combine(stage,"K VPN.exe"));
        string product=(info.ProductVersion??"").Split('+')[0];
        if(info.ProductName!="K VPN"||!Version.TryParse(product,out var version)||version!=expected)throw new IOException("Update executable identity/version does not match its release.");
    }
    public static async Task<Process> PrepareInstaller(string cache,WindowsRelease release){
        CachePath(cache);string parent=Environment.ProcessPath!;using var process=Process.GetCurrentProcess();
        var plan=new UpdatePlan(process.Id,process.StartTime.ToUniversalTime().Ticks,parent,FileHash(parent),release.Tag,cache);
        string planPath=Path.Combine(cache,"plan.json");File.WriteAllText(planPath,JsonSerializer.Serialize(plan));
        string helper=Path.Combine(cache,"K VPN Updater.exe");File.Copy(parent,helper,false);
        bool needsElevation=false;string probe=Path.Combine(Path.GetDirectoryName(parent)!,".kvpn-update-"+Guid.NewGuid().ToString("N"));
        try{using(File.Create(probe)){}File.Delete(probe);}catch(UnauthorizedAccessException){needsElevation=true;}
        var start=new ProcessStartInfo(helper){UseShellExecute=needsElevation,CreateNoWindow=!needsElevation,WindowStyle=ProcessWindowStyle.Hidden,WorkingDirectory=cache};if(needsElevation)start.Verb="runas";start.ArgumentList.Add("--apply-update");start.ArgumentList.Add(planPath);
        var child=Process.Start(start)??throw new IOException("Could not start the update installer.");
        for(int i=0;i<350;i++){if(File.Exists(Path.Combine(cache,"ready")))return child;if(child.HasExited)break;await Task.Delay(100);}
        throw new IOException("The update installer could not prepare. Your installed app was kept.");
    }
}
