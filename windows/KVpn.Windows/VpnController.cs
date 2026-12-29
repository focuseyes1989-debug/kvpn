using System.Text.Json.Nodes;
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
    private readonly TunnelTraffic traffic=new();
    public long Downloaded=>traffic.Download;public long Uploaded=>traffic.Upload;public bool TrafficAvailable=>traffic.Available;
    public void SampleTraffic(){if(Status is State.Connected or State.Connecting)traffic.Sample();}
    private DeviceVipBridge? psiphonBridge;private PsiphonProcess? psiphon;private TorProcess? tor;public bool TorUsesWarp {get;private set;}
    private DeviceVipBridge? vipBridge;private ManagedUdpSession? managedUdp;
    private LightwayProcess? lightway;private ManagedLightwayBridge? lightwayBridge;
    private DateTime nextVipCheck;private bool vipChecking;
    private async Task CheckVip(){
        if(vipChecking||Status!=State.Connected||!(Mode is "vip" or "lightway"||Mode=="psiphon"&&Preferences.PsiphonManaged)||DateTime.UtcNow<nextVipCheck)return;vipChecking=true;nextVipCheck=DateTime.UtcNow.AddMinutes(1);int run=generation;string? rejection=null;
        try{var account=await DeviceVip.Refresh(cancellation?.Token??CancellationToken.None,Mode=="psiphon"?ManagedPsiphon.Slot:Mode=="lightway"?ManagedLightway.Slot:"device-vip");string state=account["license"]!["status"]!.GetValue<string>();if(state!="active")rejection="VIP "+state.Replace('_',' ')+". Contact your administrator.";}catch(DeviceVip.ApiException error)when(error.Status==403){rejection="VIP device access was revoked. Ask your administrator for a new activation key.";}catch(Exception error)when(error is IOException or HttpRequestException or OperationCanceledException or System.Security.Cryptography.CryptographicException){}finally{vipChecking=false;}
        if(rejection==null)return;await gate.WaitAsync();try{if(run==generation&&Status==State.Connected&&(Mode is "vip" or "lightway"||Mode=="psiphon"&&Preferences.PsiphonManaged)){StopEngines();Status=State.Error;Message=rejection;Location="";Notify();}}finally{gate.Release();}
    }
    private void StopEngines(){traffic.Sample();psiphon?.Dispose();psiphon=null;psiphonBridge?.Dispose();psiphonBridge=null;managedUdp?.Dispose();managedUdp=null;lightway?.Dispose();lightway=null;lightwayBridge?.Dispose();lightwayBridge=null;vipBridge?.Dispose();vipBridge=null;tor?.Dispose();tor=null;engine.Stop();TorUsesWarp=false;}
    internal Func<Task>? BeforeTunnel;
    internal int? IspPort=>Mode=="lightway"?null:engine.Alive?engine.Port:0;
    private readonly Engine engine=new();private readonly ProfileVault vault=new();
    public Preferences Preferences {get;}=Preferences.Load();
    internal readonly NetworkHistory History=new();
    void LogState()=>History.Observe(Status,PrivateTrojan?"trojan":PrivateOutline?"outline":Mode,Message,Endpoint);
    public VpnController(){LogState();if(Mode=="dns")Message="Encrypt DNS queries; keep your normal internet route.";else if(Mode=="tor")Message="Connect for free through the Tor network.";}
    private CancellationTokenSource? cancellation;
    private readonly SemaphoreSlim gate=new(1,1);
    private int generation;
    public bool PrivateTrojan=>Mode=="shadowsocks"&&Preferences.OutlineServer=="TROJAN";
    public bool PrivateOutline=>PrivateTrojan||Mode=="shadowsocks"&&Preferences.OutlineServer=="PRIVATE";
    public bool AutoUsingReality {get;private set;}
    public bool AutoMode=>SelectedMode=="auto";
    public string Mode=>AutoMode?(AutoUsingReality?"vless-public":"warp"):SelectedMode;
    public string SelectedMode=>!Preferences.FreeVpn?"warp":Preferences.ProxyMode is "dns" or "tor" or "shadowsocks" or "vless" or "vless-public" or "vip" or "lightway" or "auto" or "openvpn-private" or "openvpn-managed" or "psiphon"?Preferences.ProxyMode:"openvpn";
    public bool SwitchingNetwork {get;private set;}
    public bool Busy=>SwitchingNetwork||Status==State.Connecting;
    private void Notify(){LogState();try{Directory.CreateDirectory(ProfileVault.DirectoryPath);File.WriteAllText(Path.Combine(ProfileVault.DirectoryPath,"connection-status.json"),JsonSerializer.Serialize(new{at=DateTimeOffset.UtcNow,state=Status.ToString(),mode=Mode=="openvpn"?"free-vpn":Mode,country=Mode=="vless-public"?Preferences.ProxyCountry:Mode=="openvpn"?(Preferences.FreeAuto?"AUTO":Preferences.FreeCountry):null,reason=engine.FailureCode,engineAlive=engine.Alive}));}catch(IOException){}catch(UnauthorizedAccessException){}Changed?.Invoke();}
    private void Stage(string message){Message=message;Notify();}
    private async Task<Profile?> TryProfile(Profile profile,bool tun,CancellationToken token){
        var elapsed=System.Diagnostics.Stopwatch.StartNew();int attempt=0;
        for(int phase=0;phase<2;phase++)foreach(string route in phase==0?WarpRoutePolicy.Candidates(profile.Endpoint):WarpRoutePolicy.PatientCandidates(profile.Endpoint)){
            TimeSpan remaining=(phase==0?WarpRoutePolicy.FastSearch:WarpRoutePolicy.Search)-elapsed.Elapsed;
            if(remaining<=TimeSpan.Zero)break;
            token.ThrowIfCancellationRequested();Endpoint=route;attempt++;Stage((tun?"Connecting":"Setup")+(phase==0?" · route ":" · slow-network retry ")+attempt);
            try{
                var candidate=profile with{Endpoint=route};
                bool verified=await WarpRoutePolicy.Probe(async probe=>{
                    await engine.Start(candidate,tun,probe);
                    return await engine.Verify(probe)&&(!tun||await engine.Verify(probe,false));
                },WarpRoutePolicy.Budget(remaining,phase==0?WarpRoutePolicy.FastProbe:WarpRoutePolicy.PatientProbe),token);
                if(verified){token.ThrowIfCancellationRequested();return candidate;}
            }
            catch(OperationCanceledException)when(token.IsCancellationRequested){throw;}
            catch(Exception error)when(error is IOException or HttpRequestException or System.Net.Sockets.SocketException){}
            bool denied=engine.NetworkAccessDenied;
            StopEngines();
            if(denied)throw new VpnAccessDeniedException("Windows denied the VPN engine network operation. Retry using the administrator launch.");
        }
        return null;
    }
    public async Task Connect(){
        if(Busy||Status==State.Connected)return;
        AutoUsingReality=false;
        traffic.Begin();int run=Interlocked.Increment(ref generation);cancellation=new();var token=cancellation.Token;Status=State.Connecting;Message="Connecting";Location="";Notify();
        await gate.WaitAsync();
        try{
            if(Preferences.IspEnabled&&BeforeTunnel!=null){
                Message="Checking original ISP…";Notify();
                await BeforeTunnel().WaitAsync(token);
            }
            if(AutoMode){await ConnectAuto(run,token);return;}
            if(Mode is "openvpn-private" or "openvpn-managed"){await ConnectPrivateOpenVpn(run,token);return;}
            if(Mode=="lightway"){
                if(!Preferences.LightwayTerms)throw new IOException("Review the Lightway test notice first.");
                var account=await ManagedLightway.Refresh(token);if(account["license"]?["status"]?.GetValue<string>()!="active")throw new IOException("Lightway "+account["license"]?["status"]?.GetValue<string>()+". Contact your administrator.");lightwayBridge=new ManagedLightwayBridge(account);var profile=ManagedLightway.NativeProfile(account,lightwayBridge.Port);Endpoint="VIP · Lightway · Managed TCP";Stage("Connecting managed Lightway…");lightway=new LightwayProcess();await lightway.Start(profile,token,account["host"]!.GetValue<string>());token.ThrowIfCancellationRequested();Status=State.Connected;ConnectedAt=DateTimeOffset.UtcNow;Message="Managed Lightway connected.";Location="Private VIP exit verified";Notify();return;
            }
            if(Mode=="dns"){Endpoint="Cloudflare · DNS over HTTPS";Stage("Checking encrypted DNS…");await engine.StartConfig(DnsOnlyConfig.Build,token);await DnsOnlyConfig.Verify(token);token.ThrowIfCancellationRequested();Status=State.Connected;ConnectedAt=DateTimeOffset.UtcNow;Location="DNS only · your IP stays unchanged";Message="Encrypted DNS is active. Ordinary traffic uses your normal connection.";Notify();return;}
            if(Mode=="psiphon"){await ConnectPsiphon(run,token);return;}
            if(Mode=="tor"){await ConnectTor(run,token);return;}
            if(Mode is "shadowsocks" or "vless" or "vless-public" or "vip" or "lightway"){await ConnectProxy(run,token);return;}
            if(Preferences.FreeVpn){await ConnectFree(run,token);return;}
            await ConnectWarp(run,token);
        }catch(OperationCanceledException)when(token.IsCancellationRequested){StopEngines();AutoUsingReality=false;Status=State.Idle;Message="Ready when you are.";Notify();}
        catch(Exception error){StopEngines();AutoUsingReality=false;Status=State.Error;Message=error is IOException?error.Message:"Could not connect. Check your network or import a WARP profile.";Notify();}
        finally{gate.Release();}
    }
    private async Task ConnectWarp(int run,CancellationToken token){
            string slot=Preferences.Imported?"imported":"personal";Profile? original=null;
            if(vault.Exists(slot)){try{original=vault.Load(slot);}catch when(!Preferences.Imported){}}
            if(!Preferences.Imported&&!vault.Exists("personal")){await ConnectFirstWarp(run,token);return;}
            if(original!=null){var working=await TryProfile(original,true,token);if(working!=null){token.ThrowIfCancellationRequested();vault.Save(slot,working);if(!Preferences.Imported)vault.ClearPending();Finish(run);return;}}
            if(AutoMode&&original!=null)throw new IOException("No verified WARP route responded within Auto mode.");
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
    }
    private async Task ConnectFirstWarp(int run,CancellationToken token){
        Profile? pending=null;if(vault.PendingFresh()){try{pending=vault.Load("pending");}catch(Exception error)when(error is IOException or System.Security.Cryptography.CryptographicException or JsonException){throw new IOException("Could not read the pending profile. The saved file was kept; retry or import a profile.");}}
        int attempt=0;var ops=new WarpFirstSetupPolicy.Operations{
            Bootstrap=i=>Profile.Parse(ProfileVault.Bootstrap(i)),
            Progress=Stage,
            Probe=async(profile,personal,ct)=>{Endpoint=profile.Endpoint;if(personal)Stage("First setup · 3/3 · checking personal route "+(++attempt));await engine.Start(profile,personal,ct);return await engine.Verify(ct)&&(!personal||await engine.Verify(ct,false));},
            Register=async(route,ct)=>{Stage("First setup · 2/3 · creating this PC's profile…");return await engine.Register(route,ct);},
            Registered=(profile,ct)=>{ct.ThrowIfCancellationRequested();vault.Save("pending",profile);return Task.CompletedTask;},
            Commit=(profile,ct)=>{ct.ThrowIfCancellationRequested();vault.Save("personal",profile);vault.ClearPending();return Task.CompletedTask;},
            Stop=StopEngines,AccessDenied=()=>engine.NetworkAccessDenied
        };
        var verified=await WarpFirstSetupPolicy.Connect(pending?.Endpoint??"188.114.99.1:500",0,ops,token,pending);token.ThrowIfCancellationRequested();Endpoint=verified.Endpoint;Finish(run);
    }
    private async Task ConnectAuto(int run,CancellationToken token){
        if(!Preferences.AutoTerms||!Preferences.TermsAccepted||!Preferences.PublicVlessTerms)throw new IOException("Review the Auto mode notice first.");
        await AutoFallbackPolicy.Connect(async ct=>{await ConnectWarp(run,ct);return Status==State.Connected;},StopEngines,async ct=>{
            AutoUsingReality=true;Status=State.Connecting;Location="";int fallbackRun=Interlocked.Increment(ref generation);Stage("WARP unavailable · switching to REALITY…");
            await ConnectProxy(fallbackRun,ct);return Status==State.Connected;
        },token);
    }
    private void Finish(int run){cancellation!.Token.ThrowIfCancellationRequested();Status=State.Connected;ConnectedAt=DateTimeOffset.UtcNow;Message="Your PC is routed through WARP.";Notify();_ = Locate(run,cancellation.Token);}
    private async Task Locate(int run,CancellationToken token){
        string result="IP location unavailable";
        try{using var client=engine.Client();using var json=JsonDocument.Parse(await client.GetStringAsync("https://ipwho.is/?fields=success,ip,country_code",token));var root=json.RootElement;if(root.GetProperty("success").GetBoolean()){
            string code=root.GetProperty("country_code").GetString()!;var country=new RegionInfo(code);result=country.EnglishName+" ("+code+")\nVPN IP · "+root.GetProperty("ip").GetString();}}
        catch(Exception){}if(run==generation&&Status==State.Connected){Location=result;Notify();}
    }
    public bool CheckAlive(){
        if(Status==State.Connected&&Mode=="lightway"&&VipAccess.State(ManagedLightway.Read())!="Active"){StopEngines();Status=State.Error;Message="Managed Lightway access is no longer active.";Notify();return false;}
        _ = CheckVip();if(Status==State.Connected&&(Mode=="lightway"?lightway?.Alive!=true:!engine.Alive||Mode=="tor"&&tor?.Alive!=true||Mode=="psiphon"&&(psiphon?.Alive!=true||Preferences.PsiphonManaged&&psiphon.ConnectionLost))){StopEngines();Status=State.Error;Message="The VPN engine stopped. Reconnect to restore protection.";Location="";Notify();return false;}return true;}
    public async Task Disconnect(){Interlocked.Increment(ref generation);cancellation?.Cancel();await gate.WaitAsync();try{StopEngines();AutoUsingReality=false;Status=State.Idle;Message=Mode=="psiphon"?"Ready to connect to your private Psiphon server.":(Mode is "openvpn-private" or "openvpn-managed")?"Ready to connect to your private OpenVPN UDP server.":AutoMode?"Ready to try WARP, then REALITY.":Mode=="dns"?"Encrypt DNS queries; keep your normal internet route.":Mode=="tor"?"Connect for free through the Tor network.":Preferences.FreeVpn?"Choose a country and connect with Free VPN.":"One tap to connect with free WARP.";Location="";Notify();}finally{gate.Release();}}
    internal static bool SupportsMode(string mode)=>mode is "warp" or "dns" or "tor" or "openvpn" or "shadowsocks" or "vless" or "vless-public" or "vip" or "lightway" or "auto" or "openvpn-private" or "openvpn-managed" or "psiphon";
    public async Task SelectNetworkAfterDisconnect(string mode,string country="AUTO",bool automatic=false){
        if(Busy)throw new IOException("Wait for the current connection operation to finish.");
        if(!SupportsMode(mode))throw new IOException("Invalid mode.");
        SwitchingNetwork=true;
        try{
            if(Status==State.Connected){Message="Disconnecting…";Notify();await Disconnect();}
            // No new connection is started: commit only after routes/engines are removed.
            SwitchingNetwork=false;
            SelectNetwork(mode,country,automatic);
        }finally{SwitchingNetwork=false;Notify();}
    }
    public void SelectMode(bool free,string country,bool automatic=false){if(Busy||Status==State.Connected)throw new IOException("Disconnect before changing networks.");Preferences.FreeVpn=free;Preferences.ProxyMode="";Preferences.FreeCountry=country;Preferences.FreeAuto=automatic;Message=free?"Choose a country and connect with Free VPN.":"One tap to connect with free WARP.";Preferences.Save();Notify();}
    public void SelectNetwork(string mode,string country="AUTO",bool automatic=false){
        if(Busy||Status==State.Connected)throw new IOException("Disconnect before changing networks.");if(!SupportsMode(mode))throw new IOException("Invalid mode.");
        if(mode=="openvpn"){SelectMode(true,country=="AUTO"?Preferences.FreeCountry:country,automatic);return;}Preferences.FreeVpn=mode!="warp";Preferences.ProxyMode=mode=="warp"?"":mode;if(mode=="shadowsocks")Preferences.OutlineServer=country;if(mode=="vless-public")Preferences.ProxyCountry=country;Preferences.Save();Message=(mode is "openvpn-private" or "openvpn-managed")?"Ready to connect · VIP OpenVPN UDP":"Ready to connect · "+mode;Notify();
    }
    public void ImportProxy(string text){if(Busy||Status==State.Connected)throw new IOException("Disconnect first.");var profile=ProxyProfile.Parse(text.Trim());if(profile.Kind!="vless")throw new IOException("Import a VLESS + REALITY key.");ProxySecrets.Save("vless-import",profile.Original);Preferences.VlessTerms=false;SelectNetwork("vless");}
    public async Task ImportVip(string text){if(Busy||Status==State.Connected)throw new IOException("Disconnect first.");await DeviceVip.Activate(text.Trim(),CancellationToken.None);Preferences.VipTerms=false;SelectNetwork("vip");}
    private async Task<bool> VerifyProxy(ProxyProfile profile,int run,string label,Profile? transport,CancellationToken token){
        token.ThrowIfCancellationRequested();Endpoint=label;Stage("Connecting · "+label+(transport==null?"":" · WARP transport")+"…");
        try{string ip=await profile.Resolve(token);await engine.StartConfig(port=>vipBridge!=null&&Mode=="vip"?vipBridge.Attach(profile.Config(port,true,ip,transport)):profile.Config(port,true,ip,transport),token);using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(TimeSpan.FromSeconds(20));
            while(!deadline.IsCancellationRequested){try{using var client=engine.Client();string trace=await client.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",deadline.Token);string? exit=trace.Split('\n').FirstOrDefault(x=>x.StartsWith("ip="))?[3..].Trim();if(!GateServer.IsPublicIp(exit??""))throw new IOException("No verified exit.");using var system=engine.Client(false);string systemTrace=await system.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",deadline.Token);if(!systemTrace.Split('\n').Any(x=>x.Trim()=="ip="+exit))throw new IOException("System tunnel did not verify.");await system.GetStringAsync("https://example.com",deadline.Token);token.ThrowIfCancellationRequested();Status=State.Connected;ConnectedAt=DateTimeOffset.UtcNow;Message=label+" connected"+(transport==null?".":" via WARP transport.");Location="VPN IP · "+exit;if(Mode=="shadowsocks"&&!PrivateOutline){Preferences.OutlinePreferWarp=transport!=null;Preferences.Save();_=RefreshOutline(run,token);}Notify();_=Locate(run,token);return true;}catch(HttpRequestException){await Task.Delay(1000,deadline.Token);}}
        }catch(OperationCanceledException)when(token.IsCancellationRequested){throw;}catch(Exception error)when(error is IOException or HttpRequestException or OperationCanceledException or System.Net.Sockets.SocketException){}
        bool denied=engine.NetworkAccessDenied;StopEngines();if(denied)throw new VpnAccessDeniedException("Windows denied the VPN engine network operation. Retry using the administrator launch.");return false;
    }
    private async Task RefreshOutline(int run,CancellationToken token){try{if(run==generation&&Status==State.Connected)await ProxyDirectory.Outline(true,token);}catch{}}
    private async Task RejectManagedUdp(int run){await gate.WaitAsync();try{if(run==generation&&Mode=="openvpn-managed"){StopEngines();Status=State.Error;Message="OpenVPN UDP access ended. Check authorization, expiry and allowance.";Location="";Notify();}}finally{gate.Release();}}
    private async Task ConnectPrivateOpenVpn(int run,CancellationToken token){
        if(!Preferences.PrivateOpenVpnTerms)throw new IOException("Review the private OpenVPN notice first.");
        managedUdp=Mode=="openvpn-managed"?await ManagedUdpSession.Start(token):null;var profile=managedUdp?.Profile??PrivateOpenVpnProfile.Parse(ProxySecrets.Load("openvpn-private"));Endpoint="VIP · OpenVPN UDP";Stage("Connecting to your private OpenVPN UDP server…");
        await engine.StartConfig(port=>managedUdp?.Config(port,true)??profile.Config(port,true),token);if(managedUdp!=null){var lease=managedUdp;_=lease.Monitor(()=>_ = RejectManagedUdp(run));}using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(TimeSpan.FromSeconds(45));
        while(!deadline.IsCancellationRequested){try{
            using var proxy=engine.Client();string trace=await proxy.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",deadline.Token);
            using var system=engine.Client(false);string direct=await system.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",deadline.Token);
            if(!trace.Split('\n').Any(s=>s.Trim()=="ip="+profile.Host)||!direct.Split('\n').Any(s=>s.Trim()=="ip="+profile.Host))throw new IOException("Private server exit did not verify.");
            await system.GetStringAsync("https://example.com/",deadline.Token);token.ThrowIfCancellationRequested();Status=State.Connected;ConnectedAt=DateTimeOffset.UtcNow;Location="Private VIP exit verified";Message="Private OpenVPN UDP connected.";Notify();_=Locate(run,token);return;
        }catch(HttpRequestException){await Task.Delay(1000,deadline.Token);}catch(IOException){await Task.Delay(1000,deadline.Token);}catch(OperationCanceledException)when(!token.IsCancellationRequested){break;}}
        token.ThrowIfCancellationRequested();throw new IOException("Private OpenVPN UDP did not verify. Check server availability and whether this network allows UDP.");
    }
    private async Task ConnectProxy(int run,CancellationToken token){
        if(Mode=="vip"){if(!Preferences.VipTerms)throw new IOException("Review the VIP server notice first.");var account=await DeviceVip.Refresh(token);string state=account["license"]!["status"]!.GetValue<string>();if(state!="active")throw new IOException("VIP "+state.Replace('_',' ')+". Contact the administrator.");vipBridge?.Dispose();vipBridge=new DeviceVipBridge(account);if(await VerifyProxy(ProxyProfile.Parse(account["vless"]!.GetValue<string>()),run,"VIP · Private server",null,token))return;}
        else if(Mode=="vless"){if(!Preferences.VlessTerms)throw new IOException("Review the imported server notice first.");if(await VerifyProxy(ProxyProfile.Parse(ProxySecrets.Load("vless-import")),run,"VLESS + REALITY",null,token))return;}
        else if(PrivateTrojan){if(!Preferences.OutlineTerms)throw new IOException("Review the private server notice first.");var profile=ProxyProfile.Parse(ProxySecrets.Load("trojan-private"),true);if(profile.Kind!="trojan")throw new IOException("Import a Trojan key.");if(await VerifyProxy(profile,run,"VIP · Trojan",null,token))return;}
        else if(PrivateOutline){if(!Preferences.OutlineTerms)throw new IOException("Review the private Outline notice first.");var profile=ProxyProfile.Parse(ProxySecrets.Load("outline-private"),true);if(profile.Kind!="shadowsocks")throw new IOException("Import an Outline ss:// key.");if(await VerifyProxy(profile,run,"VIP · Outline",null,token))return;}
        else if(Mode=="shadowsocks"){
            if(!Preferences.OutlineTerms)throw new IOException("Review the VPNBook notice first.");Profile? transport=null;if(Preferences.TermsAccepted&&vault.Exists("personal"))try{transport=vault.Load("personal");}catch{}
            for(int phase=0;phase<(transport==null?1:2);phase++){bool chained=transport!=null&&(Preferences.OutlinePreferWarp?phase==0:phase==1);Stage("Refreshing VPNBook public keys…");var keys=await ProxyDirectory.Outline(phase>0,token);foreach(var profile in keys.Where(p=>Preferences.OutlineServer=="AUTO"||Preferences.OutlineServer==p.Host).Take(3)){if(await VerifyProxy(profile,run,"Shadowsocks · "+new RegionInfo(ProxyProfile.SsCountry(profile.Host)).EnglishName,chained?transport:null,token))return;}}
        }else{
            if(!Preferences.PublicVlessTerms)throw new IOException("Review the public server notice first.");var countries=Preferences.ProxyCountry=="AUTO"?new[]{"SG","JP","HK"}:new[]{Preferences.ProxyCountry};var tried=new HashSet<string>();int attempts=0;using var budget=CancellationTokenSource.CreateLinkedTokenSource(token);budget.CancelAfter(TimeSpan.FromMinutes(3));
            try{for(int refresh=0;refresh<2&&attempts<6;refresh++)foreach(string country in countries){budget.Token.ThrowIfCancellationRequested();if(attempts>=6)break;Stage("Getting public REALITY keys · "+new RegionInfo(country).EnglishName+"…");List<ProxyProfile> keys;try{keys=await ProxyDirectory.Vless(country,refresh>0,budget.Token);}catch(IOException){continue;}int sampled=0;foreach(var profile in keys){if(sampled>=(Preferences.ProxyCountry=="AUTO"?1:3)||attempts>=6)break;if(!tried.Add(profile.Original))continue;sampled++;attempts++;if(await VerifyProxy(profile,run,"REALITY · "+new RegionInfo(country).EnglishName,null,budget.Token))return;}}}catch(OperationCanceledException)when(!token.IsCancellationRequested){}
        }
        throw new IOException("No verified proxy server responded. Refresh keys, choose another country or use WARP. Saved profiles were kept.");
    }
    private async Task ConnectPsiphon(int run,CancellationToken token){
        if(!Preferences.PsiphonTerms)throw new IOException("Review the private Psiphon notice first.");
        JsonObject? account=Preferences.PsiphonManaged?await ManagedPsiphon.Refresh(token):null;if(account!=null&&VipAccess.State(account)!="Active")throw new IOException("Managed Psiphon access is not active. Check expiry and data allowance.");var profile=PsiphonProfile.Parse(account==null?ProxySecrets.Load("psiphon-private"):account["psiphon"]!["entry"]!.GetValue<string>());Endpoint="VIP · Psiphon · Private server";Stage("Connecting private Psiphon…");
        int socks=TorRuntime.ReservePort();if(account!=null)psiphonBridge=new DeviceVipBridge(account,account["psiphon"]!["inner_port"]!.GetValue<int>());psiphon=new PsiphonProcess();await psiphon.Start(profile,socks,token,psiphonBridge?.ProxyUrl);
        await engine.StartConfig(port=>PsiphonConfig.Build(port,socks,true,profile,PsiphonRuntime.Ensure(),Preferences.PsiphonManaged),token);
        Stage("Verifying private Psiphon…");using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(TimeSpan.FromSeconds(35));
        using var proxy=engine.Client();proxy.Timeout=TimeSpan.FromSeconds(25);string proxyIp=(await proxy.GetStringAsync("https://api.ipify.org",deadline.Token)).Trim();
        using var system=engine.Client(false);system.Timeout=TimeSpan.FromSeconds(25);string systemIp=(await system.GetStringAsync("https://api.ipify.org",deadline.Token)).Trim();
        if(proxyIp!=profile.Host||systemIp!=profile.Host)throw new IOException("Private Psiphon exit did not verify. The connection was stopped.");
        await system.GetStringAsync("https://example.com/",deadline.Token);token.ThrowIfCancellationRequested();
        Status=State.Connected;ConnectedAt=DateTimeOffset.UtcNow;Message="Private Psiphon connected.";Location="Private VIP exit verified";Notify();_=Locate(run,token);
    }
    private async Task ConnectTor(int run,CancellationToken token){
        if(!Preferences.TorTerms)throw new IOException("Review the Tor notice first.");Profile? transport=null;if(Preferences.TermsAccepted&&vault.Exists("personal"))try{transport=vault.Load("personal");}catch{}
        for(int phase=0;phase<(transport==null?1:2);phase++){
            token.ThrowIfCancellationRequested();bool chained=transport!=null&&(Preferences.TorPreferWarp?phase==0:phase==1);TorUsesWarp=chained;string label=chained?"Tor via WARP":"Tor";Endpoint=label+" · Automatic circuit";Stage("Starting "+label+"…");
            try{
                Profile? selected=null;
                if(chained){selected=await TorTransportPolicy.Select(transport!,async(candidate,probe)=>{await engine.Start(candidate,false,probe);return await engine.Verify(probe);},attempt=>Stage("Checking Tor WARP transport - route "+attempt),token);engine.Stop();if(selected==null)throw new IOException("No verified WARP transport responded for Tor.");}
                int socks=TorRuntime.ReservePort(),relay=TorRuntime.ReservePort();while(relay==socks)relay=TorRuntime.ReservePort();string password=Guid.NewGuid().ToString("N");
                await engine.StartConfig(port=>TorConfig.Build(port,socks,relay,password,true,selected),token);
                tor=new TorProcess();await tor.Start(socks,relay,password,percent=>{if(run==generation)Stage("Connecting "+label+" · "+percent+"%");},token);await tor.Wait(TimeSpan.FromSeconds(chained?120:60),token);
                Stage("Verifying Tor connection…");using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(TimeSpan.FromSeconds(45));
                while(!deadline.IsCancellationRequested){try{
                    using var proxy=engine.Client();proxy.Timeout=TimeSpan.FromSeconds(25);using var throughProxy=JsonDocument.Parse(await proxy.GetStringAsync("https://check.torproject.org/api/ip",deadline.Token));var p=throughProxy.RootElement;if(!p.GetProperty("IsTor").GetBoolean())throw new IOException("Tor proxy exit not verified.");
                    using var system=engine.Client(false);system.Timeout=TimeSpan.FromSeconds(25);using var throughSystem=JsonDocument.Parse(await system.GetStringAsync("https://check.torproject.org/api/ip",deadline.Token));var d=throughSystem.RootElement;string ip=d.GetProperty("IP").GetString()??"";
                    if(!d.GetProperty("IsTor").GetBoolean()||!GateServer.IsPublicIp(ip)||p.GetProperty("IP").GetString()!=ip)throw new IOException("Tor system exit not verified.");await system.GetStringAsync("https://example.com/",deadline.Token);
                    token.ThrowIfCancellationRequested();Preferences.TorPreferWarp=chained;Preferences.Save();ConnectedAt=DateTimeOffset.UtcNow;Status=State.Connected;Message=chained?"Your PC uses Tor via personal WARP transport.":"Your PC's TCP traffic is routed through Tor.";Location="VPN IP · "+ip;Notify();_=Locate(run,token);return;
                }catch(Exception error)when(!deadline.IsCancellationRequested&&error is HttpRequestException or IOException or OperationCanceledException){await Task.Delay(1000,deadline.Token);}}
            }catch(OperationCanceledException)when(token.IsCancellationRequested){throw;}catch(Exception error)when(error is IOException or HttpRequestException or OperationCanceledException or TimeoutException or System.Net.Sockets.SocketException){}
            bool denied=engine.NetworkAccessDenied;StopEngines();if(denied)throw new IOException("Windows denied the VPN network operation. Retry using the administrator launch.");
        }
        throw new IOException("Tor could not be verified on this network. Try another VPN mode. Your profiles were kept.");
    }
    private async Task ConnectFree(int run,CancellationToken token){
        Stage("Refreshing community servers…");var directory=await GateDirectory.Load(token);
        Stage(Preferences.FreeAuto?"Auto · checking available countries…":"Checking country servers…");
        var quality=await GateQuality.Scan(directory.Servers,Preferences.FreeAuto?null:Preferences.FreeCountry,token);
        var servers=quality.Ordered(directory.Servers,Preferences.FreeAuto?null:Preferences.FreeCountry,5);
        if(servers.Count==0)throw new IOException("No compatible servers are available in this country. Select another country or WARP.");
        foreach(var server in servers){token.ThrowIfCancellationRequested();Endpoint=server.Name+" · "+server.Ip;Stage("Connecting · "+server.Name+" · server "+(servers.IndexOf(server)+1)+" / "+servers.Count+"…");
            try{await engine.StartConfig(port=>server.EngineConfig(port,true),token);using var attempt=CancellationTokenSource.CreateLinkedTokenSource(token);attempt.CancelAfter(TimeSpan.FromSeconds(35));
                using var client=engine.Client();client.Timeout=TimeSpan.FromSeconds(30);string trace="";while(!attempt.IsCancellationRequested){try{trace=await client.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",attempt.Token);break;}catch(HttpRequestException){if(engine.FailureCode is "authentication-failed" or "network-access-denied")throw new IOException("Community server connection was rejected.");await Task.Delay(1500,attempt.Token);}}attempt.Token.ThrowIfCancellationRequested();string? ip=trace.Split('\n').FirstOrDefault(x=>x.StartsWith("ip="))?[3..].Trim();if(!GateServer.IsPublicIp(ip??""))throw new IOException("No verified VPN address.");
                using var direct=engine.Client(false);string systemTrace=await direct.GetStringAsync("https://1.1.1.1/cdn-cgi/trace",attempt.Token);if(!systemTrace.Split('\n').Any(x=>x.Trim()=="ip="+ip))throw new IOException("System tunnel verification failed.");
                token.ThrowIfCancellationRequested();Status=State.Connected;ConnectedAt=DateTimeOffset.UtcNow;Message="Community VPN connected. Selected server: "+server.Name+".";Location="VPN IP · "+ip;Notify();_=Locate(run,token);return;
            }catch(OperationCanceledException)when(token.IsCancellationRequested){throw;}catch(Exception error)when(error is IOException or HttpRequestException or OperationCanceledException or System.Net.Sockets.SocketException){}bool denied=engine.NetworkAccessDenied;StopEngines();if(denied)throw new IOException("Windows denied the VPN engine socket/interface operation. Retry using the administrator launch. If it persists, review app network permissions. WARP profiles were kept.");
        }throw new IOException("No tested community server responded. Try another country or WARP. Your WARP profile was kept.");
    }
    public void Import(string text){if(Busy||Status==State.Connected)throw new IOException("Disconnect before changing profiles.");vault.Save("imported",Profile.Parse(text));Preferences.Imported=true;Preferences.FreeVpn=false;Preferences.Save();Notify();}
    public void UseDefault(){if(Busy||Status==State.Connected)throw new IOException("Disconnect before changing profiles.");Preferences.Imported=false;Preferences.FreeVpn=false;Preferences.Save();Notify();}
    public void Dispose(){managedUdp?.Dispose();lightway?.Dispose();lightwayBridge?.Dispose();Interlocked.Increment(ref generation);cancellation?.Cancel();vipBridge?.Dispose();tor?.Dispose();engine.Dispose();}
}
