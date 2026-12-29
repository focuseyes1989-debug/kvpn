using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
namespace KVpn.Windows;
public sealed class ProfileVault {
    public static readonly string DirectoryPath=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"K VPN");
    private readonly string root;
    private string FilePath(string slot)=>Path.Combine(root,slot+".bin");
    public ProfileVault():this(DirectoryPath){}
    internal ProfileVault(string directory){root=Path.GetFullPath(directory);Directory.CreateDirectory(root);}
    public bool Exists(string slot)=>File.Exists(FilePath(slot));
    public bool PendingFresh()=>Exists("pending")&&DateTime.UtcNow-File.GetLastWriteTimeUtc(FilePath("pending"))<TimeSpan.FromMinutes(30);
    public void ClearPending(){if(Exists("pending"))File.Delete(FilePath("pending"));}
    public Profile Load(string slot){byte[] data=ProtectedData.Unprotect(File.ReadAllBytes(FilePath(slot)),null,DataProtectionScope.CurrentUser);return JsonSerializer.Deserialize<Profile>(data)??throw new IOException("Invalid stored profile.");}
    public void Save(string slot,Profile profile){byte[] encrypted=ProtectedData.Protect(JsonSerializer.SerializeToUtf8Bytes(profile),null,DataProtectionScope.CurrentUser);string temp=FilePath(slot)+".tmp";File.WriteAllBytes(temp,encrypted);File.Move(temp,FilePath(slot),true);}
    public static string Bootstrap(int slot){var assembly=typeof(ProfileVault).Assembly;var name=assembly.GetManifestResourceNames().Single(n=>n.EndsWith("warp-bootstrap-"+slot+".conf"));using var stream=assembly.GetManifestResourceStream(name)!;using var reader=new StreamReader(stream);return reader.ReadToEnd();}
}
public sealed class Preferences {
    public bool IspEnabled {get;set;}
    public bool PrivateOpenVpnTerms {get;set;}
    public bool AutoTerms {get;set;}
    public bool TorTerms {get;set;}
    public bool PsiphonTerms {get;set;}
    public bool PsiphonManaged {get;set;}
    public bool TorPreferWarp {get;set;}
    public string ProxyMode {get;set;}="";
    public string ProxyCountry {get;set;}="AUTO";
    public string OutlineServer {get;set;}="AUTO";
    public bool OutlineTerms {get;set;}
    public bool VlessTerms {get;set;}
    public bool VipTerms {get;set;}
    public bool LightwayTerms {get;set;}
    public bool PublicVlessTerms {get;set;}
    public bool OutlinePreferWarp {get;set;}
    public long UpdateCheckedAt {get;set;}
    public bool Dark {get;set;}
    public bool FreeVpn {get;set;}
    public bool FreeAuto {get;set;}
    public string FreeCountry {get;set;}="JP";
    public bool FreeTermsAccepted {get;set;}
    public bool Imported {get;set;}
    public long RecoveryAt {get;set;}
    public bool TermsAccepted {get;set;}
    public static Preferences Load(){try{return JsonSerializer.Deserialize<Preferences>(File.ReadAllText(Path.Combine(ProfileVault.DirectoryPath,"settings.json")))??new();}catch{return new();}}
    public void Save(){Directory.CreateDirectory(ProfileVault.DirectoryPath);string path=Path.Combine(ProfileVault.DirectoryPath,"settings.json");File.WriteAllText(path+".tmp",JsonSerializer.Serialize(this));File.Move(path+".tmp",path,true);}
}
