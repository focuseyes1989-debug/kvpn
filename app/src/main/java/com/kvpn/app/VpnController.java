package com.kvpn.app;

import android.content.Context;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.HttpsURLConnection;

public final class VpnController {
    final IspLookup isp=new IspLookup();
    final ConnectionHistory history=new ConnectionHistory();
    void observeLog(){String mode=logProtocol(),country="";int port=0;if((mode.equals("WARP")||mode.equals("Auto")&&!autoUsingReality)&&endpoint!=null&&(status==Status.CONNECTED||message!=null&&message.toLowerCase(Locale.ROOT).contains("route"))){var match=java.util.regex.Pattern.compile("^(?:[0-9]{1,3}\\.){3}[0-9]{1,3}:([0-9]{1,5})$").matcher(endpoint);if(match.matches())port=Integer.parseInt(match.group(1));}if(mode.equals("OpenVPN")&&!freeAuto())country=freeCountry();else if(mode.equals("VLESS + REALITY")&&publicVlessMode()||mode.equals("Auto")&&autoUsingReality)country=vlessCountry();else if(mode.equals("Shadowsocks"))country=context.getSharedPreferences("settings",0).getString("outline_country","");history.observe(status.name(),message,mode,new ConnectionHistory.Info(port,usingWarpTransport,autoUsingReality,verification!=null&&verification.toLowerCase(Locale.ROOT).contains("verified"),country));}
    private String logProtocol(){return psiphonMode()?"VIP Psiphon":privateOpenVpnMode()?"VIP OpenVPN UDP":lightwayMode()?"VIP Lightway":vipMode()?"VIP":privateTrojanMode()?"VIP Trojan":privateOutlineMode()?"VIP Outline":autoMode()?"Auto":dnsMode()?"DNS only":torMode()?"Tor":vlessMode()?"VLESS + REALITY":outlineMode()?"Shadowsocks":freeMode()?"OpenVPN":"WARP";}
    public enum Status { IDLE, CONNECTING, CONNECTED, STOPPING, ERROR }
    public volatile Status status = Status.IDLE;
    public volatile String message = "Ready when you are", endpoint = "Automatic", verification = "";
    public volatile long connectedAt = 0, rx = 0, tx = 0;
    public volatile boolean usingWarpTransport, autoUsingReality;
    public boolean autoMode(){var p=context.getSharedPreferences("settings",0);return p.getBoolean("auto_mode",false)&&!p.getBoolean("free_vpn",false);}
    private final Context context;
    private final boolean nativeProcess;
    private volatile String remoteSession="";
    private volatile long remoteSeen;
    public final ProfileRepository store;
    public volatile String exitLocation = "", exitIp = "";
    private final ExecutorService locationWorker = Executors.newSingleThreadExecutor();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ScheduledExecutorService probeTimer=Executors.newSingleThreadScheduledExecutor();
    private volatile HttpsURLConnection activeWarpProbe;
    private final AtomicInteger generation = new AtomicInteger();
    private FreeVpnService freeService;
    public boolean freeMode(){return autoUsingReality||context.getSharedPreferences("settings",0).getBoolean("free_vpn",false);}
    GateTransport gateTransport(){return GateTransport.read(context.getSharedPreferences("settings",0).getString(GateTransport.KEY,"AUTO"));}
    public String freeCountry(){return context.getSharedPreferences("settings",0).getString("free_country","JP");}
    public boolean publicVlessMode(){return autoUsingReality||vlessMode()&&context.getSharedPreferences("settings",0).getBoolean("vless_public_mode",false);}
    public boolean vipMode(){return !autoUsingReality&&vlessMode()&&!publicVlessMode()&&context.getSharedPreferences("settings",0).getBoolean("vip_mode",false);}
    public boolean lightwayMode(){return vipMode()&&context.getSharedPreferences("settings",0).getBoolean("lightway_mode",false);}
    public String vlessCountry(){return context.getSharedPreferences("settings",0).getString("vless_country","AUTO");}
    public boolean dnsMode(){return freeMode()&&context.getSharedPreferences("settings",0).getBoolean("dns_only",false);}
    public boolean torMode(){return !dnsMode()&&freeMode()&&context.getSharedPreferences("settings",0).getBoolean("tor_mode",false);}
    public boolean vlessMode(){return autoUsingReality||!dnsMode()&&!torMode()&&freeMode()&&context.getSharedPreferences("settings",0).getBoolean("vless_mode",false);}
    public boolean privateTrojanMode(){return outlineMode()&&"TROJAN".equals(context.getSharedPreferences("settings",0).getString("outline_server","AUTO"));}
    public boolean privateOutlineMode(){return privateTrojanMode()||outlineMode()&&"PRIVATE".equals(context.getSharedPreferences("settings",0).getString("outline_server","AUTO"));}
    public boolean outlineMode(){return !dnsMode()&&!torMode()&&!vlessMode()&&freeMode()&&context.getSharedPreferences("settings",0).getBoolean("outline_mode",false);}
    public boolean privateOpenVpnMode(){return freeMode()&&!dnsMode()&&!torMode()&&!vlessMode()&&!outlineMode()&&context.getSharedPreferences("settings",0).getBoolean("private_openvpn",false);}
    public boolean managedPsiphonMode(){return psiphonMode()&&context.getSharedPreferences("settings",0).getBoolean("psiphon_managed",false);}
    public boolean psiphonMode(){return freeMode()&&context.getSharedPreferences("settings",0).getBoolean("psiphon_mode",false)&&!dnsMode()&&!torMode()&&!vlessMode()&&!outlineMode()&&!privateOpenVpnMode();}
    public boolean freeAuto(){return context.getSharedPreferences("settings",0).getBoolean("free_auto",false);}
    public String freeCountryName(){return psiphonMode()?"VIP Psiphon":!freeMode()?"WARP":dnsMode()?"DNS only":torMode()?"Tor":privateOpenVpnMode()?"VIP OpenVPN UDP":lightwayMode()?"Lightway":vlessMode()?"VLESS + REALITY":privateTrojanMode()?"Trojan":outlineMode()?"Shadowsocks":freeAuto()?"Auto":new Locale("",freeCountry()).getDisplayCountry(Locale.ENGLISH);}
    public VpnController(Context context){this(context,false);}
    public VpnController(Context context,boolean nativeProcess){this.context=context.getApplicationContext();this.nativeProcess=nativeProcess;store=new ProfileRepository(context);}
    public void connectRemoteFree(){if(busy()||status==Status.CONNECTED)return;autoUsingReality=false;status=Status.CONNECTING;message=freeMode()?"Preparing Free VPN…":"Preparing WARP…";connectedAt=rx=tx=0;exitLocation=exitIp=verification="";remoteSeen=SystemClock.elapsedRealtime();observeLog();remoteSession=NativeVpnIpc.start(context);}
    void acceptNativeState(android.content.Intent i){if(nativeProcess)return;String session=i.getStringExtra("session");if(session==null||(!remoteSession.isEmpty()&&!remoteSession.equals(session)))return;remoteSession=session;remoteSeen=SystemClock.elapsedRealtime();try{status=Status.valueOf(i.getStringExtra("state"));}catch(Exception ignored){return;}message=i.getStringExtra("message");endpoint=i.getStringExtra("endpoint");exitLocation=i.getStringExtra("location");exitIp=i.getStringExtra("ip");verification=i.getStringExtra("verified");rx=Math.max(0,i.getLongExtra("rx",0));tx=Math.max(0,i.getLongExtra("tx",0));connectedAt=i.getLongExtra("connected",0);usingWarpTransport=i.getBooleanExtra("warp_transport",false);autoUsingReality=i.getBooleanExtra("auto_reality",false);if(status==Status.CONNECTED&&torMode())context.getSharedPreferences("settings",0).edit().putBoolean("tor_prefer_warp",usingWarpTransport).apply();if(status==Status.CONNECTED&&freeMode()&&!dnsMode()&&!torMode()&&!vlessMode())context.getSharedPreferences("settings",0).edit().putBoolean(outlineMode()?"outline_prefer_warp":"free_prefer_warp",usingWarpTransport).apply();observeLog();}
    public void refreshRemote(){if(!nativeProcess){remoteSeen=SystemClock.elapsedRealtime();NativeVpnIpc.request(context);}}
    public void checkRemote(){if(!nativeProcess&&(status==Status.CONNECTED||busy())&&remoteSeen>0&&SystemClock.elapsedRealtime()-remoteSeen>20000){status=Status.ERROR;message="Connection service is not responding. Tap Connect to retry.";connectedAt=0;}}

    public boolean busy() { return status == Status.CONNECTING || status == Status.STOPPING; }
    public void connect(android.net.VpnService protector) {
        if(!nativeProcess){connectRemoteFree();return;}
        if (busy() || status == Status.CONNECTED) return;
        int token = generation.incrementAndGet(); status = Status.CONNECTING; message = "Preparing your connection…";
        usingWarpTransport=false;autoUsingReality=false;rx = tx = connectedAt = 0; verification = ""; exitLocation = ""; exitIp = "";
        worker.execute(() -> {
            try {
                if(nativeProcess&&autoMode()){connectAuto(protector,token);return;}
                if(nativeProcess&&freeMode()){connectFree(protector,token);return;}
                connectWarp(protector,token);
            } catch (Exception error) {
                down();
                if (token == generation.get()) { status = Status.ERROR; message = freeMode() ? (error instanceof IOException && !(error instanceof UnknownHostException) && !(error instanceof SocketTimeoutException) ? error.getMessage() : "Could not connect to Free VPN. Try another country or WARP.") : safeError(error); }
            }
        });
    }
    private void connectWarp(android.net.VpnService protector,int token)throws Exception {
                String original;
                try { original=store.load(); }
                catch(Exception unreadable) {
                    if(!autoMode() && store.usingDefault() && store.hasPersonalDefault() && recoverProfile(protector,token,"188.114.98.1:500"))return;
                    if(token!=generation.get())return;
                    throw new IOException("Could not read the saved profile or recover it. The saved profile was kept. Try another network or import a configuration.");
                }
                if(store.needsDeviceProfile()){connectFirstWarp(protector,token,original);return;}
                boolean auto = context.getSharedPreferences("settings", 0).getBoolean("auto_endpoint", true);
                List<String> endpoints=WarpRoutePolicy.candidates(ConfigTools.endpoint(original),auto);
                long searchStart=SystemClock.elapsedRealtime();
                List<String> slowRoutes=new ArrayList<>();
                if(!endpoints.isEmpty())slowRoutes.add(endpoints.get(0));
                if(auto){if(!slowRoutes.contains("188.114.98.1:500"))slowRoutes.add("188.114.98.1:500");slowRoutes.add("188.114.98.205:4500");}
                int attempt = 0;
                for(int pass=0;pass<2;pass++)for (String candidate : pass==0?endpoints:slowRoutes) {
                    long deadline=searchStart+(autoMode()?(pass==0?30000:40000):(pass==0?WarpRoutePolicy.FAST_SEARCH_MS:WarpRoutePolicy.SEARCH_MS));
                    if(SystemClock.elapsedRealtime()+2000>=deadline)break;
                    if (token != generation.get()) return;
                    if (!ConfigTools.validEndpoint(candidate)) continue;
                    attempt++; endpoint = candidate; message = (pass==0?"Connecting · route ":"Slow-network retry · route ") + attempt;
                    long routeStarted=SystemClock.elapsedRealtime();
                    android.util.Log.i("KVPN","WARP route start: "+candidate+" · "+(pass==0?"fast":"patient"));
                    String configText = ConfigTools.withEndpoint(original, candidate);
                    try {
                        up(protector,configText,candidate);
                        // A running VPN interface is not proof of a working internet connection.
                        int budget=WarpRoutePolicy.remaining(deadline,SystemClock.elapsedRealtime(),pass==0?WarpRoutePolicy.FAST_PROBE_MS:WarpRoutePolicy.SLOW_PROBE_MS);
                        String trace = verify(token,budget);
                        if (token != generation.get()) { down(); return; }
                        if (trace.contains("warp=on") || trace.contains("warp=plus")) {
                            if(store.usingDefault())store.savePersonalDefault(configText);else store.save(configText);
                            verification = "WARP verified";
                            connectedAt = SystemClock.elapsedRealtime(); status = Status.CONNECTED;
                            message = "Your WARP connection is active";
                            android.util.Log.i("KVPN","WARP connected in "+(SystemClock.elapsedRealtime()-searchStart)+" ms · "+candidate);
                            lookupExitLocation(token); updateStatistics(); return;
                        }
                    } catch (Exception error) { android.util.Log.w("KVPN","Route attempt failed: "+error.getClass().getSimpleName()); }
                    down();
                    android.util.Log.i("KVPN","WARP route unavailable after "+(SystemClock.elapsedRealtime()-routeStarted)+" ms");
                }
                // Network failures alone must not interrupt route discovery with a registration.
                if(!autoMode() && store.usingDefault() && store.hasPersonalDefault()) {
                    if(recoverProfile(protector,token,ConfigTools.endpoint(original)))return;
                    if(token!=generation.get())return;
                }
                throw new IOException("No working WARP route found. Your saved profile was kept. Try mobile data or Wi-Fi, change the endpoint, or import another WARP profile.");
    }
    private void connectFirstWarp(android.net.VpnService protector,int token,String original)throws Exception {
        boolean automatic=context.getSharedPreferences("settings",0).getBoolean("auto_endpoint",true);final int[] attempt={0};
        WarpFirstSetupPolicy.Result result=WarpFirstSetupPolicy.connect(ConfigTools.endpoint(original),store.setupSlot(),automatic,autoMode()?WarpFirstSetupPolicy.AUTO_MS:WarpFirstSetupPolicy.SETUP_MS,SystemClock::elapsedRealtime,()->token!=generation.get(),new WarpFirstSetupPolicy.Operations(){
            public void missed(int slot,int port,int budget,long elapsed){history.setupMiss(slot,port,budget,elapsed);}
            public String setupProfile(int slot)throws Exception{return store.setupProfile(slot);}
            public boolean probe(String profile,String route,int budget,boolean personal,int slot)throws Exception{
                endpoint=route;message=personal?"First setup · 3/3 · checking personal route "+(++attempt[0]):"First setup · 1/3 · profile "+(slot+1)+" · route "+(++attempt[0]);
                long started=SystemClock.elapsedRealtime();up(protector,ConfigTools.withEndpoint(profile,route),route);
                int remaining=WarpRoutePolicy.remaining(started+budget,SystemClock.elapsedRealtime(),budget);String trace=verify(token,remaining);
                return trace.contains("warp=on")||trace.contains("warp=plus");
            }
            public String register(int budget)throws Exception{message="First setup · 2/3 · creating your device profile…";try{return WarpApi.register(budget,()->token!=generation.get());}catch(InterruptedException canceled){throw canceled;}catch(Exception unavailable){throw new IOException("Device registration failed.");}}
            public void stop(){down();}
            public void commit(String personal,String route)throws Exception{
                if(token!=generation.get())throw new InterruptedException("Setup canceled");
                store.savePersonalDefault(ConfigTools.withEndpoint(personal,route));
            }
        });
        if(token!=generation.get()){down();return;}endpoint=result.route;verification="WARP verified";connectedAt=SystemClock.elapsedRealtime();status=Status.CONNECTED;message="Your personal WARP connection is active";lookupExitLocation(token);updateStatistics();
    }
    private void connectAuto(android.net.VpnService protector,int token)throws Exception {
        var prefs=context.getSharedPreferences("settings",0);
        if(!prefs.getBoolean("auto_terms_accepted",false)||!prefs.getBoolean("warp_terms_accepted",false)||!prefs.getBoolean("vless_public_terms",false))throw new IOException("Review the Auto mode notice first.");
        AutoFallbackPolicy.connect(()->{connectWarp(protector,token);return status==Status.CONNECTED;},this::down,()->{
            if(!(protector instanceof FreeVpnService))throw new IOException("Restart Auto mode from the app.");
            autoUsingReality=true;usingWarpTransport=false;freeService=(FreeVpnService)protector;
            message="WARP unavailable · switching to REALITY…";
            connectPublicVless(token);return status==Status.CONNECTED;
        },()->token!=generation.get());
    }
    public boolean managedUdpMode(){return privateOpenVpnMode()&&context.getSharedPreferences("settings",0).getBoolean("managed_openvpn",false);}
    private void connectPrivateOpenVpn(int token)throws Exception {
        if(!context.getSharedPreferences("settings",0).getBoolean("private_openvpn_terms",false))throw new IOException("Review the private OpenVPN notice first.");
        ManagedUdpSession managed=managedUdpMode()?freeService.prepareManagedUdp():null;
        PrivateOpenVpnProfile profile=managed==null?PrivateOpenVpnProfile.parse(new ProfileStore(context,"openvpn_private").load()):managed.profile;
        endpoint="VIP · OpenVPN UDP";message="Connecting to your private OpenVPN UDP server…";
        if(managed==null)freeService.startPrivateOpenVpnEngine(profile);else freeService.startManagedUdp(managed);long until=SystemClock.elapsedRealtime()+45000;
        while(token==generation.get()&&SystemClock.elapsedRealtime()<until){
            String trace=freeTrace(),ip="",country="";for(String line:trace.split("\n")){if(line.startsWith("ip="))ip=line.substring(3).trim();if(line.startsWith("loc="))country=line.substring(4).trim();}
            if(profile.host.equals(ip)){
                if(token!=generation.get()){down();return;}
                verification="Private OpenVPN verified";exitIp=ip;exitLocation=ExitCountry.label(country);connectedAt=SystemClock.elapsedRealtime();message="Private OpenVPN UDP connection active";status=Status.CONNECTED;lookupExitLocation(token);return;
            }
            Thread.sleep(1000);
        }
        freeService.stopEngine();if(token==generation.get())throw new IOException("Private OpenVPN UDP did not verify. Check server availability and whether this network allows UDP.");
    }
    private void connectDns(int token)throws Exception {
        endpoint="Cloudflare · DNS over HTTPS";message="Checking encrypted DNS…";
        freeService.startDnsEngine();
        long until=SystemClock.elapsedRealtime()+20000;
        while(token==generation.get()&&SystemClock.elapsedRealtime()<until){
            android.net.Network network=ownedFreeNetwork();
            if(network!=null){try{if(DnsOnlyProbe.verify(network)){if(token!=generation.get()){down();return;}verification="Encrypted DNS verified";exitLocation="DNS only · your IP stays unchanged";exitIp="";connectedAt=SystemClock.elapsedRealtime();message="Encrypted DNS is active";status=Status.CONNECTED;return;}}catch(Exception ignored){}}
            Thread.sleep(500);
        }
        if(token==generation.get())throw new IOException("Encrypted DNS could not be reached on this network. Try WARP; your profiles were kept.");
    }
    private void connectFree(android.net.VpnService protector,int token)throws Exception {
        if(!(protector instanceof FreeVpnService))throw new IOException("Restart Free VPN from the app.");
        freeService=(FreeVpnService)protector;if(psiphonMode()){connectPsiphon(token);return;}if(dnsMode()){connectDns(token);return;}if(torMode()){connectTor(token);return;}if(vlessMode()){connectVless(token);return;}if(privateOpenVpnMode()){connectPrivateOpenVpn(token);return;}if(outlineMode()){connectOutline(token);return;}message="Refreshing community servers…";
        List<GateDirectory.Server> directory=GateRepository.forConnection(context).servers;
        message=freeAuto()?"Auto · checking available countries…":"Checking country servers…";
        GateTransport protocol=gateTransport();
        String region=freeAuto()?null:freeCountry();
        List<GateDirectory.Server> tcp=protocol==GateTransport.UDP?Collections.emptyList():GateTransport.TCP.filter(directory);
        GateQuality.Result quality=tcp.isEmpty()?new GateQuality.Result(Collections.emptyMap(),Collections.emptySet()):
                GateQuality.scan(tcp,region,(GateQuality.Protector)protector::protect,()->token!=generation.get());
        if(token!=generation.get())return;
        String transport=null;var prefs=context.getSharedPreferences("settings",0);
        if(prefs.getBoolean("warp_terms_accepted",false)&&store.hasPersonalDefault()){try{transport=store.personalTransportProfile();}catch(Exception ignored){}}
        List<String> warpRoutes=transport==null?Collections.emptyList():
                WarpRoutePolicy.candidates(ConfigTools.endpoint(transport),prefs.getBoolean("auto_endpoint",true));
        boolean preferWarp=transport!=null&&prefs.getBoolean("free_prefer_warp",false);
        String lastUdp=prefs.getString("gate_last_UDP","");
        String lastTcp=prefs.getString("gate_last_TCP","");
        String lastRelay=prefs.getString("gate_verified_route","");
        if(warpRoutes.contains(lastRelay)){
            warpRoutes.remove(lastRelay);
            warpRoutes.add(0,lastRelay);
        }
        boolean triedTcp=false;
        for(int phase=0;phase<(transport==null?1:2);phase++){
            boolean chained=transport!=null&&(preferWarp?phase==0:phase==1);
            GateTransport phaseProtocol=protocol==GateTransport.AUTO&&triedTcp?GateTransport.TCP:protocol;
            int budget=protocol==GateTransport.UDP?10:5;
            List<GateDirectory.Server> servers=phaseProtocol.attempts(directory,quality,region,budget,lastUdp,lastTcp);
            int count=servers.size();
            if(count==0)throw new IOException("No compatible OpenVPN "+protocol.label()+" servers. Refresh countries or choose another protocol.");
            for(int i=0;i<count;i++){
                if(token!=generation.get())return;GateDirectory.Server server=servers.get(i);usingWarpTransport=chained;endpoint=server.name()+" · OpenVPN "+server.transport();message=(chained?"Via WARP transport":"Connecting")+" · OpenVPN "+server.transport()+" · "+server.name()+" · server "+(i+1)+" / "+count;
                try{
                    String route=chained?transport:null;
                    if(server.transport()==GateTransport.TCP)triedTcp=true;
                    // Give both protocols a chance on the preferred relay, then vary the path.
                    if(chained&&!warpRoutes.isEmpty()){
                        int slot=i<2||i%2==1?0:i/2;
                        route=ConfigTools.withEndpoint(transport,warpRoutes.get(slot%warpRoutes.size()));
                    }
                    freeService.startEngine(server,route);
                    int timeout=server.transport()==GateTransport.UDP?(protocol==GateTransport.AUTO?8500:12000):15000;
                    long until=SystemClock.elapsedRealtime()+timeout;
                    while(token==generation.get()&&SystemClock.elapsedRealtime()<until){
                        String trace=freeTrace();String ip="",country="";for(String line:trace.split("\n")){if(line.startsWith("ip="))ip=line.substring(3).trim();if(line.startsWith("loc="))country=line.substring(4).trim();}
                        if(GateDirectory.publicIp(ip)){if(token!=generation.get()){down();return;}verification="VPN verified";exitIp=ip;exitLocation=ExitCountry.label(country);connectedAt=SystemClock.elapsedRealtime();message="OpenVPN "+server.transport()+(chained?" active via WARP transport":" active");var verified=prefs.edit().putBoolean("free_prefer_warp",chained)
                                .putString("gate_last_"+server.transport(),server.ip);
                            if(chained)verified.putString("gate_verified_route",ConfigTools.endpoint(route));
                            verified.apply();status=Status.CONNECTED;lookupExitLocation(token);return;}
                        Thread.sleep(1500);
                    }
                }catch(Exception error){android.util.Log.w("KVPN","Community server attempt failed: "+error.getClass().getSimpleName());}
                freeService.stopEngine();
            }
        }
        if(token==generation.get())throw new IOException("No tested community server responded. Choose another country or connect WARP to refresh its transport. Your profiles were kept.");
    }
    private void connectPsiphon(int token)throws Exception{
        if(!context.getSharedPreferences("settings",0).getBoolean("psiphon_terms",false))throw new IOException("Review the private Psiphon notice first.");
        PsiphonProfile profile=PsiphonProfile.parse(managedPsiphonMode()?new com.kvpn.vip.DeviceVip(context,"device-psiphon").load().getJSONObject("psiphon").getString("entry"):new ProfileStore(context,"psiphon_private").load());usingWarpTransport=false;endpoint="VIP · Psiphon · Private server";message="Connecting private Psiphon…";freeService.startPsiphon(()->token==generation.get());
        long until=SystemClock.elapsedRealtime()+30000;while(token==generation.get()&&SystemClock.elapsedRealtime()<until){try{String ip="",country="";for(String line:freeTrace().split("\n")){if(line.startsWith("ip="))ip=line.substring(3).trim();if(line.startsWith("loc="))country=line.substring(4).trim();}if(profile.host.equals(ip)){if(token!=generation.get()){down();return;}verification="Psiphon verified";exitIp=ip;exitLocation=ExitCountry.label(country);connectedAt=SystemClock.elapsedRealtime();message="Private Psiphon connection active";status=Status.CONNECTED;lookupExitLocation(token);return;}}catch(Exception ignored){}Thread.sleep(1000);}
        freeService.stopEngine();if(token==generation.get())throw new IOException("Private Psiphon internet access could not be verified. Check the profile, server and network.");
    }
    private void connectTor(int token)throws Exception{
        var prefs=context.getSharedPreferences("settings",0);
        if(!prefs.getBoolean("tor_terms_accepted",false))throw new IOException("Review the Tor connection notice first.");
        String transport=null;if(prefs.getBoolean("warp_terms_accepted",false)&&store.hasPersonalDefault()){try{transport=store.personalTransportProfile();}catch(Exception ignored){}}
        boolean prefer=transport!=null&&prefs.getBoolean("tor_prefer_warp",false);IOException last=new IOException("Tor could not connect. Your profiles were kept.");
        for(int phase=0;phase<(transport==null?1:2);phase++){
            if(token!=generation.get())return;boolean chained=transport!=null&&(prefer?phase==0:phase==1);usingWarpTransport=chained;String label=chained?"Tor via WARP":"Tor";endpoint=label+" · Automatic circuit";message="Starting "+label+"…";
            try{
                freeService.startTor(chained?transport:null,()->token==generation.get(),progress->{if(token==generation.get())message=chained?progress.replace("Tor ·","Tor via WARP ·"):progress;});
                if(token!=generation.get())return;message="Verifying Tor connection…";
                long deadline=SystemClock.elapsedRealtime()+45000;
                while(token==generation.get()&&SystemClock.elapsedRealtime()<deadline){
                    try{
                        android.net.Network network=ownedFreeNetwork();if(network==null)throw new IOException("VPN network unavailable");
                        org.json.JSONObject result=new org.json.JSONObject(torGet(network,"https://check.torproject.org/api/ip"));
                        String ip=result.optString("IP","");if(!result.optBoolean("IsTor",false)||!GateDirectory.publicIp(ip))throw new IOException("Tor exit not verified");
                        torGet(network,"https://example.com/");
                        if(token!=generation.get())return;verification="Tor verified";exitIp=ip;connectedAt=SystemClock.elapsedRealtime();message=chained?"Tor active via personal WARP transport":"Your Tor connection is active";prefs.edit().putBoolean("tor_prefer_warp",chained).apply();status=Status.CONNECTED;lookupExitLocation(token);return;
                    }catch(Exception ignored){}Thread.sleep(1000);
                }
                last=new IOException("Tor started but internet access through Tor could not be verified. Try another VPN mode or reconnect. Your profiles were kept.");
            }catch(IOException error){last=error;}
            freeService.stopEngine();
        }
        if(token==generation.get())throw last;
    }
    android.net.Network ownedFreeNetwork(){
        android.net.ConnectivityManager cm=(android.net.ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
        android.net.Network newest=null,active=cm.getActiveNetwork();
        for(android.net.Network n:cm.getAllNetworks()){
            android.net.NetworkCapabilities caps=cm.getNetworkCapabilities(n);android.net.LinkProperties links=cm.getLinkProperties(n);if(caps==null||!caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)||links==null)continue;
            boolean own=false,full=false;for(android.net.LinkAddress a:links.getLinkAddresses())if("172.29.91.1".equals(a.getAddress().getHostAddress()))own=true;for(android.net.RouteInfo route:links.getRoutes())if(route.isDefaultRoute())full=true;
            if(!own||full==dnsMode())continue;
            if(n.equals(active))return n;if(newest==null||n.getNetworkHandle()>newest.getNetworkHandle())newest=n;
        }return newest;
    }
    private String torGet(android.net.Network network,String url)throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)network.openConnection(new URL(url),Proxy.NO_PROXY);c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setUseCaches(false);try(InputStream in=c.getInputStream()){if(c.getResponseCode()!=200)throw new IOException("Tor HTTPS check failed");return new String(Streams.read(in,32768),StandardCharsets.UTF_8);}finally{c.disconnect();}
    }
    private void connectVless(int token)throws Exception{
        if(publicVlessMode()){connectPublicVless(token);return;}
        if(!context.getSharedPreferences("settings",0).getBoolean("vless_terms_accepted",false))throw new IOException("Review the imported server connection notice first.");
        VlessProfile profile=vipMode()?null:VlessProfile.parse(new ProfileStore(context,"vless_import").load());usingWarpTransport=false;endpoint=lightwayMode()?"VIP · Lightway · Managed TCP":vipMode()?"VIP · Private server":profile.label();message=lightwayMode()?"Connecting Lightway…":vipMode()?"Connecting VIP…":"Connecting VLESS + REALITY…";
        try{if(lightwayMode())freeService.startLightwayEngine();else if(vipMode())freeService.startDeviceVipEngine();else freeService.startVlessEngine(profile);long until=SystemClock.elapsedRealtime()+45000;
            while(token==generation.get()&&SystemClock.elapsedRealtime()<until){String trace=freeTrace(),ip="",country="";for(String line:trace.split("\n")){if(line.startsWith("ip="))ip=line.substring(3).trim();if(line.startsWith("loc="))country=line.substring(4).trim();}
                if(GateDirectory.publicIp(ip)&&(!lightwayMode()||freeService.lightwayOnline()&&ip.equals(freeService.lightwayHost()))){if(token!=generation.get()){down();return;}verification="VPN verified";exitIp=ip;exitLocation=ExitCountry.label(country);connectedAt=SystemClock.elapsedRealtime();message=lightwayMode()?"Managed Lightway connection active":"VLESS + REALITY connection active";status=Status.CONNECTED;lookupExitLocation(token);return;}Thread.sleep(1200);
            }
        }catch(Exception error){if(token==generation.get())throw new IOException(vipMode()?"VIP could not connect: "+error.getMessage():"VLESS connection failed. Check the imported key and server availability.");}
        freeService.stopEngine();if(token==generation.get())throw new IOException("VLESS server did not verify. Check the key or use another network. Your profiles were kept.");
    }
    private void connectPublicVless(int token)throws Exception{
        if(!context.getSharedPreferences("settings",0).getBoolean("vless_public_terms",false))throw new IOException("Review the public server notice first.");
        String selected=vlessCountry();List<String> countries=selected.equals("AUTO")?Arrays.asList("SG","JP","HK"):Collections.singletonList(selected);Set<String> tried=new HashSet<>();int attempts=0;long deadline=SystemClock.elapsedRealtime()+180000;usingWarpTransport=false;
        for(int refresh=0;refresh<2&&attempts<6;refresh++)for(String code:countries){
            if(attempts>=6||SystemClock.elapsedRealtime()>=deadline)break;
            if(token!=generation.get())return;message="Getting public REALITY keys · "+new Locale("",code).getDisplayCountry(Locale.ENGLISH)+"…";
            VlessDirectory.Keys keys;try{keys=VlessDirectory.keys(context,code,refresh==1);}catch(IOException error){continue;}
            int perCountry=0;for(VlessProfile profile:keys.profiles){if(token!=generation.get())return;if(perCountry>=(selected.equals("AUTO")?1:3)||attempts>=6||SystemClock.elapsedRealtime()>=deadline)break;if(!tried.add(profile.key))continue;perCountry++;attempts++;
                endpoint="VLESS · "+new Locale("",code).getDisplayCountry(Locale.ENGLISH);message="Connecting REALITY · "+new Locale("",code).getDisplayCountry(Locale.ENGLISH)+" · "+attempts;
                try{freeService.startVlessEngine(profile);long until=Math.min(deadline,SystemClock.elapsedRealtime()+20000);
                    while(token==generation.get()&&SystemClock.elapsedRealtime()<until){String trace=freeTrace(),ip="",country="";for(String line:trace.split("\n")){if(line.startsWith("ip="))ip=line.substring(3).trim();if(line.startsWith("loc="))country=line.substring(4).trim();}
                        if(GateDirectory.publicIp(ip)){if(token!=generation.get()){down();return;}verification="REALITY verified";exitIp=ip;exitLocation=ExitCountry.label(country);connectedAt=SystemClock.elapsedRealtime();message=autoMode()?"Auto · REALITY active (WARP unavailable)":"Public VLESS + REALITY active";status=Status.CONNECTED;lookupExitLocation(token);return;}Thread.sleep(1000);
                    }
                }catch(Exception ignored){}freeService.stopEngine();
            }
            if(attempts>=6)break;
        }
        if(token==generation.get())throw new IOException("Public REALITY servers did not verify. Choose another country or refresh via WARP. Your imported key was kept.");
    }
    private void connectOutline(int token)throws Exception{
        var prefs=context.getSharedPreferences("settings",0);if(privateOutlineMode()){connectPrivateOutline(token);return;}if(!prefs.getBoolean("outline_terms_accepted",false))throw new IOException("Accept the free provider terms in K VPN first.");
        message="Refreshing VPNBook public keys…";OutlineProvider.Result result=OutlineProvider.load(context);String selected=prefs.getString("outline_server","AUTO");
        List<OutlineServer> servers=new ArrayList<>();for(OutlineServer server:result.servers)if(selected.equals("AUTO")||server.host.equals(selected))servers.add(server);
        if(servers.isEmpty())throw new IOException("Selected free server is unavailable. Refresh the provider list.");
        String transport=null;if(prefs.getBoolean("warp_terms_accepted",false)&&store.hasPersonalDefault()){try{transport=store.personalTransportProfile();}catch(Exception ignored){}}
        boolean preferWarp=transport!=null&&prefs.getBoolean("outline_prefer_warp",false);
        for(int phase=0;phase<(transport==null?1:2);phase++){
         boolean chained=transport!=null&&(preferWarp?phase==0:phase==1);
         for(int i=0;i<servers.size();i++){
            if(token!=generation.get())return;OutlineServer server=servers.get(i);usingWarpTransport=chained;endpoint=server.label();message=(chained?"Via WARP · ":"")+"Shadowsocks · "+server.label()+" · "+(i+1)+" / "+servers.size();
            try{freeService.startOutlineEngine(server,chained?transport:null);long until=SystemClock.elapsedRealtime()+(chained||transport==null?35000:20000);
                while(token==generation.get()&&SystemClock.elapsedRealtime()<until){String trace=freeTrace(),ip="",country="";for(String line:trace.split("\n")){if(line.startsWith("ip="))ip=line.substring(3).trim();if(line.startsWith("loc="))country=line.substring(4).trim();}
                    if(GateDirectory.publicIp(ip)){if(token!=generation.get()){down();return;}verification="VPN verified";exitIp=ip;exitLocation=ExitCountry.label(country);connectedAt=SystemClock.elapsedRealtime();message=chained?"Shadowsocks active via WARP transport · VPNBook":"Shadowsocks connection active · VPNBook";prefs.edit().putBoolean("outline_prefer_warp",chained).apply();status=Status.CONNECTED;lookupExitLocation(token);OutlineProvider.refreshWhileConnected(context,()->token==generation.get()&&status==Status.CONNECTED);return;}Thread.sleep(1200);
                }
            }catch(Exception error){android.util.Log.w("KVPN","Shadowsocks attempt failed: "+error.getClass().getSimpleName());}
            freeService.stopEngine();
         }
        }
        if(token==generation.get())throw new IOException("Free Shadowsocks servers did not respond. Refresh keys, choose another provider server or use WARP/VPN Gate. Existing profiles were kept.");
    }
    private void connectPrivateOutline(int token)throws Exception{
        if(privateTrojanMode()){connectTrojan(token);return;}
        OutlineServer server=OutlineServer.parsePrivate(new ProfileStore(context,"outline_private").load());
        usingWarpTransport=false;endpoint="VIP · Outline";message="Connecting private Outline…";
        try{freeService.startOutlineEngine(server,null);long until=SystemClock.elapsedRealtime()+45000;
            while(token==generation.get()&&SystemClock.elapsedRealtime()<until){String trace=freeTrace(),ip="",country="";for(String line:trace.split("\n")){if(line.startsWith("ip="))ip=line.substring(3).trim();if(line.startsWith("loc="))country=line.substring(4).trim();}
                if(GateDirectory.publicIp(ip)){if(token!=generation.get()){down();return;}verification="VPN verified";exitIp=ip;exitLocation=ExitCountry.label(country);connectedAt=SystemClock.elapsedRealtime();message="Private Outline connection active";status=Status.CONNECTED;lookupExitLocation(token);return;}Thread.sleep(1000);
            }
        }catch(Exception ignored){}freeService.stopEngine();if(token==generation.get())throw new IOException("Private Outline could not connect. Ask your administrator to check the key, expiry and allowance.");
    }
    private void connectTrojan(int token)throws Exception{
        TrojanProfile profile=TrojanProfile.parse(new ProfileStore(context,"trojan_private").load());usingWarpTransport=false;endpoint="VIP · Trojan";message="Connecting private Trojan…";
        try{freeService.startTrojanEngine(profile);long until=SystemClock.elapsedRealtime()+45000;while(token==generation.get()&&SystemClock.elapsedRealtime()<until){String ip="",country="";for(String line:freeTrace().split("\n")){if(line.startsWith("ip="))ip=line.substring(3).trim();if(line.startsWith("loc="))country=line.substring(4).trim();}if(GateDirectory.publicIp(ip)){if(token!=generation.get()){down();return;}exitIp=ip;exitLocation=ExitCountry.label(country);verification="VPN verified";connectedAt=SystemClock.elapsedRealtime();status=Status.CONNECTED;message="Private Trojan connection active";lookupExitLocation(token);return;}Thread.sleep(1000);}}catch(Exception ignored){}freeService.stopEngine();if(token==generation.get())throw new IOException("Trojan could not connect. Check the key, TLS certificate, expiry and allowance with your provider.");
    }
    private String freeTrace(){
        android.net.ConnectivityManager cm=(android.net.ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
        for(android.net.Network network:cm.getAllNetworks()){
            android.net.NetworkCapabilities caps=cm.getNetworkCapabilities(network);android.net.LinkProperties links=cm.getLinkProperties(network);boolean ours=false;if(links!=null)for(android.net.LinkAddress address:links.getLinkAddresses())if("172.29.91.1".equals(address.getAddress().getHostAddress()))ours=true;if(caps==null||!caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)||!ours)continue;
            HttpsURLConnection c=null;try{c=(HttpsURLConnection)network.openConnection(new URL("https://1.1.1.1/cdn-cgi/trace"),Proxy.NO_PROXY);c.setConnectTimeout(4000);c.setReadTimeout(4000);c.setUseCaches(false);try(InputStream in=c.getInputStream()){return new String(Streams.read(in,8192),StandardCharsets.UTF_8);}}catch(IOException ignored){}finally{if(c!=null)c.disconnect();}
        }return "";
    }
    private boolean recoverProfile(android.net.VpnService protector,int token,String savedEndpoint) {
        if(!store.recoveryAllowed()) { android.util.Log.i("KVPN","Profile recovery cooldown active"); return false; }
        try {
            LinkedHashSet<String> routes=new LinkedHashSet<>();
            routes.add(savedEndpoint);routes.add("188.114.98.1:500");
            List<String> setup=new ArrayList<>();
            for(String candidate:routes)for(int slot=0;slot<4;slot++)setup.add(ConfigTools.withEndpoint(store.setupProfile(slot),candidate));
            message="Recovery · checking setup routes…";
            final String[] verifiedEndpoint={savedEndpoint};
            boolean recovered=ProfileRecovery.recover(setup,new ProfileRecovery.Steps(){
                public boolean active(){return token==generation.get() && status==Status.CONNECTING;}
                public boolean verify(String config)throws Exception {
                    if(!active())return false;
                    down();endpoint=ConfigTools.endpoint(config);
                    try {
                        up(protector,config,endpoint);
                        String trace=VpnController.this.verify(token);
                        boolean valid=trace.contains("warp=on")||trace.contains("warp=plus");
                        if(valid)verifiedEndpoint[0]=endpoint;
                        return valid;
                    }catch(Exception error){down();return false;}
                }
                public boolean beginRegistration(){return active() && store.beginRecoveryRegistration();}
                public String register()throws Exception {
                    message="Recovery · creating a new personal profile…";
                    String replacement=ConfigTools.withEndpoint(WarpApi.register(),verifiedEndpoint[0]);
                    message="Recovery · verifying the new profile…";
                    return replacement;
                }
                public void commit(String config)throws Exception {store.savePersonalDefault(config);}
            });
            if(recovered && token==generation.get()) {
                verification="WARP verified";connectedAt=SystemClock.elapsedRealtime();status=Status.CONNECTED;
                message="Personal profile recovered";lookupExitLocation(token);updateStatistics();
                android.util.Log.i("KVPN","Personal profile recovery verified and saved");return true;
            }
        }catch(Exception error){android.util.Log.w("KVPN","Profile recovery failed: "+error.getClass().getSimpleName());}
        down();return false;
    }
    private void up(android.net.VpnService protector,String configText,String candidate)throws Exception {
        if(!(protector instanceof FreeVpnService))throw new IOException("Restart WARP from the app.");
        freeService=(FreeVpnService)protector;freeService.startWarpEngine(configText);
        // Android publishes the VPN before its route/socket policy has settled.
        // Do not start the HTTPS probe against the interface being replaced.
        Thread.sleep(1500);
    }
    private String verify(int token) throws Exception {
        return verify(token,WarpRoutePolicy.SLOW_PROBE_MS);
    }
    private String verify(int token,int budgetMs) throws Exception {
        if(budgetMs<=0)return "";
        long deadline=SystemClock.elapsedRealtime()+budgetMs;
        while(token==generation.get()&&ownedFreeNetwork()==null&&SystemClock.elapsedRealtime()<deadline)Thread.sleep(100);
        for (int retry = 0; retry < 2 && token == generation.get(); retry++) {
            int remaining=WarpRoutePolicy.remaining(deadline,SystemClock.elapsedRealtime(),budgetMs);
            if(remaining<=0)return "";
            // The certificate covers 1.1.1.1. An IP URL avoids negative DNS caches poisoning later route attempts.
            android.net.Network network=ownedFreeNetwork();if(network==null){Thread.sleep(500);continue;}
            HttpsURLConnection connection = (HttpsURLConnection)network.openConnection(new URL("https://1.1.1.1/cdn-cgi/trace"),Proxy.NO_PROXY);
            connection.setConnectTimeout(Math.min(2500,remaining)); connection.setReadTimeout(Math.min(2500,remaining)); connection.setUseCaches(false);
            activeWarpProbe=connection;
            ScheduledFuture<?> expiry=probeTimer.schedule(connection::disconnect,remaining,TimeUnit.MILLISECONDS);
            try (InputStream in = connection.getInputStream()) {
                String trace = new String(Streams.read(in, 8192), StandardCharsets.UTF_8);
                android.util.Log.i("KVPN","WARP trace checked: "+(trace.contains("warp=on")||trace.contains("warp=plus")?"verified":"not WARP"));
                if (trace.contains("warp=on") || trace.contains("warp=plus")) return trace;
            } catch (IOException error) { android.util.Log.i("KVPN","WARP trace request: "+error.getClass().getSimpleName()); }
            finally { expiry.cancel(false);if(activeWarpProbe==connection)activeWarpProbe=null;connection.disconnect(); }
        }
        return "";
    }
    private void lookupExitLocation(int token) {
        exitLocation = "Checking VPN IP location…";
        locationWorker.execute(() -> {
            String label = "IP location unavailable", ip = "";
            HttpsURLConnection connection = null;
            try {
                if (token != generation.get() || status != Status.CONNECTED) return;
                // Unprotected request follows the VPN; never use the WireGuard endpoint's location.
                android.net.ConnectivityManager connectivity = (android.net.ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
                android.net.Network vpnNetwork = ownedFreeNetwork();
                if (vpnNetwork == null) throw new IOException("VPN network unavailable");
                connection = (HttpsURLConnection)vpnNetwork.openConnection(new URL("https://ipwho.is/?fields=success,ip,country_code"),Proxy.NO_PROXY);
                connection.setConnectTimeout(5000); connection.setReadTimeout(5000); connection.setUseCaches(false);
                try (InputStream in = connection.getInputStream()) {
                    org.json.JSONObject data = new org.json.JSONObject(new String(Streams.read(in,8192),StandardCharsets.UTF_8));
                    if (data.optBoolean("success",false)) {
                        String code = data.optString("country_code","");
                        label = ExitCountry.label(code);
                        ip = data.optString("ip","");
                        if (label.isEmpty() || !ip.matches("[0-9a-fA-F:.]{3,45}")) { label="IP location unavailable"; ip=""; }
                    }
                }
            } catch (Exception ignored) { }
            finally { if (connection != null) connection.disconnect(); }
            if (token == generation.get() && status == Status.CONNECTED) { exitIp=ip; exitLocation=label; }
        });
    }
    public void disconnect() {
        rejectOrDisconnect(null);
    }
    void rejectVip(String reason){rejectOrDisconnect(reason);}
    private void rejectOrDisconnect(String reason) {
        if(status==Status.IDLE||status==Status.STOPPING)return;
        if(!nativeProcess){status=Status.STOPPING;message="Disconnecting…";remoteSeen=SystemClock.elapsedRealtime();observeLog();NativeVpnIpc.stop(context,remoteSession);return;}
        generation.incrementAndGet(); status = Status.STOPPING; message = "Disconnecting…";
        HttpsURLConnection probe=activeWarpProbe;if(probe!=null)probeTimer.execute(probe::disconnect);
        worker.execute(() -> { down(); connectedAt = 0; verification = ""; autoUsingReality=false; status = reason==null?Status.IDLE:Status.ERROR; message = reason==null?"Ready when you are":reason; });
    }
    private void down() {
        usingWarpTransport=false;
        if(freeService!=null){freeService.stopEngine();freeService=null;}
    }
    boolean ownsNativeService(FreeVpnService service){return freeService==service;}
    /** The native foreground service publishes counters for every network mode. */
    public void updateStatistics(){}
    public static String safeError(Exception error) {
        if (error instanceof java.net.UnknownHostException) return "Cannot reach WARP. Check your internet connection or import a profile.";
        if (error instanceof java.net.SocketTimeoutException) return "WARP request timed out. Try another network or import a profile.";
        if (error instanceof FileNotFoundException) return "Set up your WARP profile first.";
        if (error instanceof IOException && error.getMessage() != null && !error.getMessage().contains("PrivateKey")) return error.getMessage();
        return "Could not connect. Check your WARP profile and internet connection.";
    }
}
