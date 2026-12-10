using System.Globalization;
using System.IO;
using System.Net.Http;
using System.Text.Json;
namespace KVpn.Windows;
public sealed class VpnController:IDisposable {
    public enum State {Idle,Connecting,Connected,Error}
    public State Status {get;private set;}
    public string Message {get;private set;}="One tap to connect with free WARP.";
    public string Endpoint {get;private set;}="Automatic route";
    public string Location {get;private set;}="";
    public DateTimeOffset ConnectedAt {get;private set;}
    public event Action? Changed;
    private readonly Engine engine=new();private readonly ProfileVault vault=new();
    public Preferences Preferences {get;}=Preferences.Load();
    private CancellationTokenSource? cancellation;
    private readonly SemaphoreSlim gate=new(1,1);
    private int generation;
    public bool Busy=>Status==State.Connecting;
    private void Notify()=>Changed?.Invoke();
    private void Stage(string message){Message=message;Notify();}
    private static IEnumerable<string> Routes(string? first)=>new[]{first,"188.114.99.1:500","188.114.98.1:500","188.114.98.205:4500","162.159.192.1:500","162.159.193.1:500","162.159.195.1:500","188.114.97.1:500"}.Where(x=>!string.IsNullOrEmpty(x)).Select(x=>x!).Distinct();
    private async Task<Profile?> TryProfile(Profile profile,bool tun,CancellationToken token){
        foreach(string route in Routes(profile.Endpoint)){
            token.ThrowIfCancellationRequested();Endpoint=route;Stage((tun?"Connecting":"Setup")+" · trying a WARP route…");
            try{var candidate=profile with{Endpoint=route};await engine.Start(candidate,tun,token);if(await engine.Verify(token)&&(!tun||await engine.Verify(token,false)))return candidate;}
            catch(OperationCanceledException)when(token.IsCancellationRequested){throw;}
            catch(Exception error)when(error is IOException or HttpRequestException or System.Net.Sockets.SocketException){}
            engine.Stop();
        }
        return null;
    }
    public async Task Connect(){
        if(Busy||Status==State.Connected)return;
        int run=Interlocked.Increment(ref generation);cancellation=new();var token=cancellation.Token;Status=State.Connecting;Location="";Notify();
        await gate.WaitAsync();
        try{
            string slot=Preferences.Imported?"imported":"personal";Profile? original=null;
            if(vault.Exists(slot)){try{original=vault.Load(slot);}catch when(!Preferences.Imported){}}
            if(original!=null){var working=await TryProfile(original,true,token);if(working!=null){token.ThrowIfCancellationRequested();vault.Save(slot,working);if(!Preferences.Imported)vault.ClearPending();Finish(run);return;}}
            if(Preferences.Imported)throw new IOException("Imported profile could not connect. Try a different profile or select built-in Free WARP.");
            if(vault.PendingFresh()){var pending=vault.Load("pending");var working=await TryProfile(pending,true,token);if(working!=null){token.ThrowIfCancellationRequested();vault.Save("personal",working);vault.ClearPending();Finish(run);return;}throw new IOException("A new personal profile is saved, but the Windows tunnel could not connect. Retry or try another network.");}
            long now=DateTimeOffset.UtcNow.ToUnixTimeSeconds();if(original!=null&&Preferences.RecoveryAt>0&&now-Preferences.RecoveryAt<1800)throw new IOException("Recovery is cooling down. Retry after 30 minutes or import your own WARP profile.");
            Profile? replacement=null;
            for(int i=0;i<4&&replacement==null;i++){
                token.ThrowIfCancellationRequested();Stage("First setup / recovery · finding a setup route…");
                var bootstrap=Profile.Parse(ProfileVault.Bootstrap(i));var working=await TryProfile(bootstrap,false,token);if(working==null)continue;
                token.ThrowIfCancellationRequested();if(original!=null){Preferences.RecoveryAt=now;Preferences.Save();}Stage("Creating this PC's personal profile…");
                replacement=await engine.Register(working.Endpoint,token);
                token.ThrowIfCancellationRequested();vault.Save("pending",replacement);
            }
            if(replacement==null)throw new IOException("No WARP route responded. Try another network or import a WARP profile. Saved profiles were kept.");
            Stage("Verifying your new personal connection…");var verified=await TryProfile(replacement,true,token);
            token.ThrowIfCancellationRequested();if(verified==null)throw new IOException("The new profile could not be verified. Your previous saved profile was kept.");
            vault.Save("personal",verified);vault.ClearPending();Finish(run);
        }catch(OperationCanceledException)when(token.IsCancellationRequested){engine.Stop();Status=State.Idle;Message="Ready when you are.";Notify();}
        catch(Exception error){engine.Stop();Status=State.Error;Message=error is IOException?error.Message:"Could not connect. Check your network or import a WARP profile.";Notify();}
        finally{gate.Release();}
    }
    private void Finish(int run){cancellation!.Token.ThrowIfCancellationRequested();Status=State.Connected;ConnectedAt=DateTimeOffset.UtcNow;Message="Your PC is routed through WARP.";Notify();_ = Locate(run,cancellation.Token);}
    private async Task Locate(int run,CancellationToken token){
        string result="IP location unavailable";
        try{using var client=engine.Client();using var json=JsonDocument.Parse(await client.GetStringAsync("https://ipwho.is/?fields=success,ip,country_code",token));var root=json.RootElement;if(root.GetProperty("success").GetBoolean()){
            string code=root.GetProperty("country_code").GetString()!;var country=new RegionInfo(code);result=country.EnglishName+" ("+code+")\nVPN IP · "+root.GetProperty("ip").GetString();}}
        catch(Exception){}if(run==generation&&Status==State.Connected){Location=result;Notify();}
    }
    public bool CheckAlive(){if(Status==State.Connected&&!engine.Alive){Status=State.Error;Message="The VPN engine stopped. Reconnect to restore protection.";Location="";Notify();return false;}return true;}
    public async Task Disconnect(){Interlocked.Increment(ref generation);cancellation?.Cancel();await gate.WaitAsync();try{engine.Stop();Status=State.Idle;Message="One tap to connect with free WARP.";Location="";Notify();}finally{gate.Release();}}
    public void Import(string text){if(Busy||Status==State.Connected)throw new IOException("Disconnect before changing profiles.");vault.Save("imported",Profile.Parse(text));Preferences.Imported=true;Preferences.Save();Notify();}
    public void UseDefault(){if(Busy||Status==State.Connected)throw new IOException("Disconnect before changing profiles.");Preferences.Imported=false;Preferences.Save();Notify();}
    public void Dispose(){Interlocked.Increment(ref generation);cancellation?.Cancel();engine.Dispose();}
}
