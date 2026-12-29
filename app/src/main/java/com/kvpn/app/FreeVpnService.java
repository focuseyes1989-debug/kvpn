package com.kvpn.app;
import android.app.*;
import android.content.*;
import android.net.VpnService;
import android.os.*;
import com.kvpn.kvpnengine.Engine;
import com.kvpn.kvpnengine.Kvpnengine;

/** Owns the isolated native engine for WARP, DNS-only and community modes. */
public final class FreeVpnService extends VpnService {
 private String session="";
 private com.kvpn.vip.VipBridge vipBridge;private volatile LightwaySession lightway;private String lightwayAddress="";
 private ManagedUdpSession managedUdp;
 private long nextVipCheck;private final java.util.concurrent.atomic.AtomicBoolean vipChecking=new java.util.concurrent.atomic.AtomicBoolean();
 private final java.util.concurrent.ExecutorService vipChecks=java.util.concurrent.Executors.newSingleThreadExecutor();
 private BroadcastReceiver requests;
 private android.net.Network underlying;
 private android.net.ConnectivityManager connectivity;
 private final android.net.ConnectivityManager.NetworkCallback networkCallback=new android.net.ConnectivityManager.NetworkCallback(){@Override public void onLost(android.net.Network network){if(network.equals(underlying)&&controller!=null&&controller.ownsNativeService(FreeVpnService.this)&&(controller.busy()||controller.status==VpnController.Status.CONNECTED)) {controller.disconnect();monitorSoon();}}};
 private PowerManager.WakeLock connectingWake;
 private VpnController controller;private volatile Engine engine;private ParcelFileDescriptor tun;private TorSession torSession;private PsiphonSession psiphonSession;
 private long monitorRuns,trafficSamples,notificationUpdates;
 private long visibleUntil;private String publishedState="",notifiedState="";
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable finishIdle=()->{if(controller.status==VpnController.Status.IDLE||controller.status==VpnController.Status.ERROR)stopSelf();};
 private String stateKey(){return controller.status+"|"+controller.message+"|"+controller.endpoint+"|"+controller.exitLocation+"|"+controller.exitIp+"|"+controller.verification+"|"+controller.connectedAt+"|"+controller.usingWarpTransport+"|"+controller.autoUsingReality;}
 private String notificationKey(){return controller.status+"|"+controller.message+"|"+controller.freeCountryName();}
 private void monitorSoon(){handler.removeCallbacks(monitor);handler.post(monitor);}
 private final Runnable monitor=new Runnable(){public void run(){
  monitorRuns++;if(controller.status==VpnController.Status.CONNECTED&&controller.psiphonMode()&&psiphonSession!=null&&psiphonSession.failed())controller.rejectVip("Private Psiphon service stopped. Tap Connect to retry.");
  if(controller.status==VpnController.Status.CONNECTED&&controller.lightwayMode()&&lightway!=null&&lightway.failed()){controller.rejectVip(lightway.failure());}
  boolean visible=ConnectionMonitorPolicy.visible(SystemClock.elapsedRealtime(),visibleUntil,getSystemService(PowerManager.class).isInteractive());
  if(visible)sampleTraffic();String state=stateKey();
  checkVip(visible);
  if(ConnectionMonitorPolicy.publish(visible,publishedState,state)){NativeVpnIpc.publish(FreeVpnService.this,controller,session);publishedState=state;}
  if(controller.status!=VpnController.Status.CONNECTING&&connectingWake.isHeld())connectingWake.release();
  if(controller.status==VpnController.Status.IDLE||controller.status==VpnController.Status.ERROR){stopForeground(STOP_FOREGROUND_REMOVE);handler.postDelayed(finishIdle,5000);return;}
  String nextNotification=notificationKey();if(!nextNotification.equals(notifiedState)){getSystemService(NotificationManager.class).notify(8,notification());notificationUpdates++;notifiedState=nextNotification;}
  handler.postDelayed(this,ConnectionMonitorPolicy.delay(controller.busy(),visible));
 }};
 private void checkVip(boolean visible){
  long now=SystemClock.elapsedRealtime();if(controller.status!=VpnController.Status.CONNECTED||!(controller.vipMode()||controller.managedPsiphonMode())||now<nextVipCheck||!vipChecking.compareAndSet(false,true))return;
  nextVipCheck=now+(visible?60000:300000);String current=session;
  vipChecks.execute(()->{String rejected=null;try{org.json.JSONObject account=new com.kvpn.vip.DeviceVip(this,controller.managedPsiphonMode()?"device-psiphon":controller.lightwayMode()?"device-lightway":"device-vip").refresh(socket->protect(socket));String state=account.getJSONObject("license").getString("status");if(!"active".equals(state))rejected="VIP "+state.replace('_',' ')+". Contact your administrator.";}catch(com.kvpn.vip.DeviceVip.ApiException e){if(e.status==403)rejected="VIP device access was revoked. Ask your administrator for a new activation key.";}catch(Exception ignored){}finally{vipChecking.set(false);}if(rejected!=null){String reason=rejected;handler.post(()->{if(current.equals(session)&&controller.status==VpnController.Status.CONNECTED&&(controller.vipMode()||controller.managedPsiphonMode())){controller.rejectVip(reason);monitorSoon();}});}});
 }
 @Override public void onCreate(){super.onCreate();connectingWake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"KVPN:connecting");connectingWake.setReferenceCounted(false);controller=((KApplication)getApplication()).controller();connectivity=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);connectivity.registerNetworkCallback(new android.net.NetworkRequest.Builder().addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_VPN).addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),networkCallback);requests=new BroadcastReceiver(){public void onReceive(Context c,Intent i){if(i.hasExtra("ui_visible")){long now=SystemClock.elapsedRealtime();boolean wasVisible=now<visibleUntil,visible=i.getBooleanExtra("ui_visible",false);visibleUntil=visible?now+ConnectionMonitorPolicy.UI_LEASE_MS:0;if(wasVisible!=visible)monitorSoon();}else{sampleTraffic();NativeVpnIpc.publish(FreeVpnService.this,controller,session);}}};registerReceiver(requests,new IntentFilter(NativeVpnIpc.REQUEST),NativeVpnIpc.PERMISSION,null,Build.VERSION.SDK_INT>=33?Context.RECEIVER_NOT_EXPORTED:0);getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("community-vpn","VPN connection",NotificationManager.IMPORTANCE_LOW));}
 private Notification notification(){PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,FreeVpnService.class).setAction(TunnelService.STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);return new Notification.Builder(this,"community-vpn").setSmallIcon(R.drawable.ic_notification).setContentTitle(controller.psiphonMode()?"K VPN · VIP Psiphon":controller.privateOpenVpnMode()?"K VPN · VIP OpenVPN UDP":controller.autoMode()?"K VPN · Auto":controller.dnsMode()?"K VPN · DNS only":controller.freeMode()?"K VPN · Free VPN":"K VPN · WARP").setContentText(controller.status==VpnController.Status.CONNECTED?"Connected · "+(controller.autoUsingReality?"REALITY":controller.freeCountryName()):controller.message).setOngoing(true).setContentIntent(open).addAction(new Notification.Action.Builder(null,"Disconnect",stop).build()).build();}
 @Override public int onStartCommand(Intent intent,int flags,int id){
  handler.removeCallbacks(finishIdle);
  if(intent!=null&&TunnelService.STOP.equals(intent.getAction())){String requested=intent.getStringExtra("session");if(session.isEmpty()&&requested!=null)session=requested;if(requested==null||requested.isEmpty()||requested.equals(session))controller.disconnect();}
  else if(intent!=null&&NativeVpnIpc.CONNECT.equals(intent.getAction())){
   boolean auto=intent.getBooleanExtra("auto_mode",false);if(auto&&(!intent.getBooleanExtra("auto_consent",false)||!intent.getBooleanExtra("warp_consent",false)||!intent.getBooleanExtra("vless_consent",false))){stopSelf();return START_NOT_STICKY;}
   boolean psiphon=intent.getBooleanExtra("psiphon",false);boolean privateUdp=intent.getBooleanExtra("private_openvpn",false);boolean warp=intent.getBooleanExtra("warp",false);boolean dnsOnly=intent.getBooleanExtra("dns_only",false);boolean tor=intent.getBooleanExtra("tor",false),vless=intent.getBooleanExtra("vless",false),outline=intent.getBooleanExtra("outline",false);if(warp?!(intent.getBooleanExtra("warp_consent",false)||intent.getBooleanExtra("imported",false)):!dnsOnly&&!(psiphon?intent.getBooleanExtra("psiphon_consent",false):privateUdp?intent.getBooleanExtra("private_openvpn_consent",false):tor?intent.getBooleanExtra("tor_consent",false):vless?intent.getBooleanExtra("vless_consent",false):outline?intent.getBooleanExtra("outline_consent",false):intent.getBooleanExtra("free_consent",false))){stopSelf();return START_NOT_STICKY;}
   session=intent.getStringExtra("session");String country=intent.getStringExtra("country");if(country==null||!java.util.Arrays.asList(java.util.Locale.getISOCountries()).contains(country)){stopSelf();return START_NOT_STICKY;}
   getSharedPreferences("free-settings",0).edit().putBoolean("psiphon_managed",intent.getBooleanExtra("psiphon_managed",false)).putBoolean("psiphon_mode",psiphon).putBoolean("psiphon_terms",intent.getBooleanExtra("psiphon_consent",false)).putBoolean("managed_openvpn",intent.getBooleanExtra("managed_openvpn",false)).putBoolean("private_openvpn",privateUdp).putBoolean("private_openvpn_terms",intent.getBooleanExtra("private_openvpn_consent",false)).putBoolean("auto_mode",auto).putBoolean("auto_terms_accepted",intent.getBooleanExtra("auto_consent",false)).putBoolean("auto_endpoint",intent.getBooleanExtra("auto_endpoint",true)).putBoolean("dns_only",dnsOnly).putBoolean("free_vpn",!warp).putBoolean("vless_mode",vless).putBoolean("vip_mode",intent.getBooleanExtra("vip",false)).putBoolean("lightway_mode",intent.getBooleanExtra("lightway",false)).putBoolean("vless_public_mode",intent.getBooleanExtra("vless_public",false)).putString("vless_country",intent.getStringExtra("vless_country")==null?"AUTO":intent.getStringExtra("vless_country")).putBoolean("vless_public_terms",(auto||intent.getBooleanExtra("vless_public",false))&&intent.getBooleanExtra("vless_consent",false)).putBoolean("vless_terms_accepted",intent.getBooleanExtra("vless_consent",false)).putString(GateTransport.KEY,GateTransport.read(intent.getStringExtra(GateTransport.KEY)).name()).putString("free_country",country).putBoolean("free_auto",intent.getBooleanExtra("auto",false)).putBoolean("outline_prefer_warp",intent.getBooleanExtra("outline_prefer_warp",false)).putBoolean("outline_mode",outline).putBoolean("outline_terms_accepted",intent.getBooleanExtra("outline_consent",false)).putString("outline_server",intent.getStringExtra("outline_server")==null?"AUTO":intent.getStringExtra("outline_server")).putBoolean("free_terms_accepted",intent.getBooleanExtra("free_consent",false)).putBoolean("warp_terms_accepted",intent.getBooleanExtra("warp_consent",false)).putBoolean("free_prefer_warp",intent.getBooleanExtra("prefer_warp",false)).commit();
   getSharedPreferences("free-settings",0).edit().putBoolean("tor_mode",tor).putBoolean("tor_prefer_warp",intent.getBooleanExtra("tor_prefer_warp",false)).putBoolean("tor_terms_accepted",intent.getBooleanExtra("tor_consent",false)).commit();
   if(warp)getSharedPreferences("profiles",0).edit().putBoolean("use_imported",intent.getBooleanExtra("imported",false)).commit();
   visibleUntil=intent.getBooleanExtra("ui_visible",false)?SystemClock.elapsedRealtime()+ConnectionMonitorPolicy.UI_LEASE_MS:0;publishedState="";notifiedState=notificationKey();
   startForeground(8,notification());connectingWake.acquire(240000);controller.connect(this);
  }else{stopSelf();return START_NOT_STICKY;}
  handler.removeCallbacks(monitor);handler.postDelayed(monitor,500);return START_NOT_STICKY;
 }
 public synchronized void startEngine(GateDirectory.Server server,String warpTransport)throws Exception{
  org.json.JSONObject config=new org.json.JSONObject(server.engineConfig());if(warpTransport!=null)NativeWarpTransport.attach(config,warpTransport);startConfig(config,server.name(),false);
 }
 public synchronized void startDeviceVipEngine()throws Exception{
  nextVipCheck=SystemClock.elapsedRealtime()+60000;
  stopTunnel();com.kvpn.vip.DeviceVip identity=new com.kvpn.vip.DeviceVip(this);org.json.JSONObject account=identity.refresh(socket->protect(socket));
  String state=account.getJSONObject("license").getString("status");if(!"active".equals(state))throw new java.io.IOException("VIP "+state.replace('_',' ')+". Contact your administrator.");
  VlessProfile profile=VlessProfile.parse(account.getString("vless"));org.json.JSONObject config=new org.json.JSONObject(profile.engineConfig(account.getString("host")));
  com.kvpn.vip.VipBridge bridge=new com.kvpn.vip.VipBridge(identity,account,socket->protect(socket));
  try{bridge.attach(config);startConfig(config,"VIP",true);vipBridge=bridge;}catch(Exception e){bridge.close();throw e;}
 }
 public synchronized void startLightwayEngine()throws Exception{
  stopTunnel();nextVipCheck=SystemClock.elapsedRealtime()+60000;
  com.kvpn.vip.DeviceVip identity=new com.kvpn.vip.DeviceVip(this,"device-lightway");org.json.JSONObject account=identity.refresh(socket->protect(socket));
  if(!"active".equals(account.getJSONObject("license").optString("status")))throw new java.io.IOException("Lightway access is not active. Check expiry and allowance.");
  android.net.Network physical=null;for(android.net.Network n:connectivity.getAllNetworks()){android.net.NetworkCapabilities caps=connectivity.getNetworkCapabilities(n);if(caps!=null&&!caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)&&caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)){physical=n;if(n.equals(connectivity.getActiveNetwork()))break;}}
  if(physical==null)throw new java.io.IOException("No underlying internet network is available.");underlying=physical;
  com.kvpn.vip.LightwayBridge bridge=new com.kvpn.vip.LightwayBridge(identity,account,socket->protect(socket));
  try{Builder builder=new Builder().setSession("K VPN · Managed Lightway").setUnderlyingNetworks(new android.net.Network[]{physical}).setMtu(1350).addAddress("172.29.91.1",32).addRoute("0.0.0.0",0).addDnsServer("1.1.1.1");
   // No IPv6 address/route/allowFamily: Android blocks this unsupported family.
   try{builder.addDisallowedApplication("com.kvpn.manager");}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
   tun=builder.establish();if(tun==null)throw new java.io.IOException("Android VPN permission is required.");
   LightwaySession current=new LightwaySession(this,bridge,()->handler.post(()->{if(lightway!=null&&lightway.failed()&&controller.ownsNativeService(this)&&controller.lightwayMode()&&(controller.status==VpnController.Status.CONNECTED||controller.busy())){controller.rejectVip("Lightway ended. Check network, expiry and data allowance.");monitorSoon();}}));
   lightway=current;lightwayAddress=account.getString("host");current.start(tun.getFd(),account);controller.rx=controller.tx=0;
  }catch(Exception|LinkageError error){bridge.close();stopTunnel();throw new java.io.IOException("Could not start managed Lightway.",error);}
 }
 public boolean lightwayOnline(){LightwaySession current=lightway;return current!=null&&current.online();}
 public String lightwayHost(){return lightwayAddress;}
 public synchronized void startVlessEngine(VlessProfile profile)throws Exception{
  String ip="";for(java.net.InetAddress address:java.net.InetAddress.getAllByName(profile.host))if(address instanceof java.net.Inet4Address&&GateDirectory.publicIp(address.getHostAddress())){ip=address.getHostAddress();break;}
  if(ip.isEmpty())throw new java.io.IOException("Server address unavailable.");startConfig(new org.json.JSONObject(profile.engineConfig(ip)),profile.label(),true);
 }
 public synchronized void startTrojanEngine(TrojanProfile profile)throws Exception{String ip="";for(java.net.InetAddress address:java.net.InetAddress.getAllByName(profile.host))if(address instanceof java.net.Inet4Address&&GateDirectory.publicIp(address.getHostAddress())){ip=address.getHostAddress();break;}if(ip.isEmpty())throw new java.io.IOException("Public server address unavailable.");startConfig(new org.json.JSONObject(profile.engineConfig(ip)),"VIP · Trojan",true);}
 public synchronized void startOutlineEngine(OutlineServer server,String warpTransport)throws Exception{
  String ip="";for(java.net.InetAddress address:java.net.InetAddress.getAllByName(server.host))if(address instanceof java.net.Inet4Address&&GateDirectory.publicIp(address.getHostAddress())){ip=address.getHostAddress();break;}
  if(ip.isEmpty())throw new java.io.IOException("Provider address unavailable.");org.json.JSONObject config=new org.json.JSONObject(server.engineConfig(ip));if(warpTransport!=null)NativeWarpTransport.attach(config,warpTransport);startConfig(config,"Shadowsocks · "+server.label(),true);
 }
 public ManagedUdpSession prepareManagedUdp()throws Exception{return new ManagedUdpSession(this,socket->protect(socket));}
 public synchronized void startManagedUdp(ManagedUdpSession lease)throws Exception{
  try{startConfig(lease.config(),"VIP · Managed OpenVPN UDP",true);managedUdp=lease;lease.monitor(()->handler.post(()->{if(managedUdp==lease){controller.rejectVip("OpenVPN UDP access ended. Check device authorization, expiry and allowance.");monitorSoon();}}));}catch(Exception e){lease.close();throw e;}
 }
 public synchronized void startPrivateOpenVpnEngine(PrivateOpenVpnProfile profile)throws Exception{startConfig(new org.json.JSONObject(profile.engineConfig()),"VIP · OpenVPN UDP",true);}
 public synchronized void startDnsEngine()throws Exception{startConfig(DnsOnlyConfig.build(),"DNS only",true);}
 public synchronized void startWarpEngine(String profile)throws Exception{startConfig(NativeWarpTransport.tunnel(profile),"WARP",true);}
 private synchronized void startConfig(org.json.JSONObject config,String label,boolean secret)throws Exception{
  stopTunnel();org.json.JSONArray interfaces=new org.json.JSONArray();String defaultName="";
  android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
  for(android.net.Network network:cm.getAllNetworks()){
   android.net.NetworkCapabilities caps=cm.getNetworkCapabilities(network);android.net.LinkProperties links=cm.getLinkProperties(network);
   if(caps==null||links==null||caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)||!caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET))continue;
   String name=links.getInterfaceName();if(name==null)continue;java.net.NetworkInterface nic=java.net.NetworkInterface.getByName(name);if(nic==null)continue;
   org.json.JSONArray addresses=new org.json.JSONArray();for(android.net.LinkAddress a:links.getLinkAddresses())addresses.put(a.toString());
   interfaces.put(new org.json.JSONObject().put("Name",name).put("Index",nic.getIndex()).put("MTU",nic.getMTU()).put("Addresses",addresses));
   if(defaultName.isEmpty()||network.equals(cm.getActiveNetwork())){defaultName=name;underlying=network;}
  }
  if(defaultName.isEmpty())throw new java.io.IOException("No underlying internet network is available.");
  Builder builder=new Builder().setSession("K VPN · "+label).setUnderlyingNetworks(new android.net.Network[]{underlying}).setMtu(1280);
  // The private administrator app must be able to re-enable this device after
  // disabling its VIP allowance. Other apps remain inside the VPN.
  try{builder.addDisallowedApplication("com.kvpn.manager");}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
  if(controller.dnsMode())builder.addAddress("172.29.91.1",32).addAddress("fdfe:dcba:9911::1",128).addRoute("172.29.91.2",32).addRoute("fdfe:dcba:9911::2",128).addDnsServer("172.29.91.2").addDnsServer("fdfe:dcba:9911::2");
  else builder.addAddress("172.29.91.1",30).addAddress("fdfe:dcba:9911::1",126).addRoute("0.0.0.0",0).addRoute("::",0).addDnsServer("1.1.1.1");
  tun=builder.establish();
  if(tun==null)throw new java.io.IOException("Android VPN permission is required.");
  try{if(BuildConfig.NATIVE_DIAGNOSTICS&&!secret){java.io.File log=new java.io.File(getExternalFilesDir(null),"free-vpn-diagnostics.log");try(java.io.FileOutputStream clear=new java.io.FileOutputStream(log)){}config.getJSONObject("log").put("output",log.getAbsolutePath());}engine=Kvpnengine.start(config.toString(),tun.getFd(),fd->protect(fd),interfaces.toString(),defaultName);controller.rx=controller.tx=0;}catch(Exception|LinkageError e){if(controller.dnsMode()||BuildConfig.NATIVE_DIAGNOSTICS&&!secret)android.util.Log.w("KVPN","Free engine startup: "+String.valueOf(e.getMessage()).replaceAll("[A-Za-z0-9+/]{32,}={0,2}","[redacted]").replaceAll("[\\r\\n]"," "));stopEngine();throw new java.io.IOException("Could not start the Free VPN engine.",e);}
 }
 public void sampleTraffic(){trafficSamples++;LightwaySession session=lightway;if(session!=null){controller.rx=session.bridge.downloaded();controller.tx=session.bridge.uploaded();return;}Engine current=engine;if(current==null)return;long rx=current.downloaded(),tx=current.uploaded();if(current==engine){controller.rx=Math.max(0,rx);controller.tx=Math.max(0,tx);}}
 public void startPsiphon(java.util.function.BooleanSupplier active)throws Exception{
  stopEngine();PsiphonSession session=new PsiphonSession(this,controller.managedPsiphonMode());psiphonSession=session;try{int port=session.awaitPort(active);if(!active.getAsBoolean())return;startConfig(TorConfig.tunnel(port),"VIP · Psiphon",true);}catch(Exception error){stopEngine();throw error;}
 }
 public void startTor(String warp,java.util.function.BooleanSupplier active,java.util.function.Consumer<String> progress)throws Exception{
  stopEngine();android.net.Network physical=null;for(android.net.Network n:connectivity.getAllNetworks()){android.net.NetworkCapabilities caps=connectivity.getNetworkCapabilities(n);if(caps!=null&&!caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)&&caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)){physical=n;if(n.equals(connectivity.getActiveNetwork()))break;}}
  if(physical==null)throw new java.io.IOException("No underlying internet network is available.");
  torSession=new TorSession(this,physical,warp!=null);int port=torSession.awaitPort(active);if(!active.getAsBoolean())return;
  startConfig(warp==null?TorConfig.tunnel(port):TorConfig.viaWarp(port,torSession.relayPort(),torSession.relayPassword(),warp),"Tor",true);
  if(!torSession.bootstrap(active,progress,warp==null?60000:120000)&&active.getAsBoolean())throw new java.io.IOException("Tor could not reach its network. This Wi-Fi may block Tor. Try another VPN mode; your profiles were kept.");
 }
 private synchronized void stopTunnel(){sampleTraffic();if(managedUdp!=null){managedUdp.close();managedUdp=null;}if(lightway!=null){lightway.close();lightway=null;lightwayAddress="";}if(vipBridge!=null){vipBridge.close();vipBridge=null;}if(engine!=null){try{engine.close();}catch(Exception ignored){}engine=null;}if(tun!=null){try{tun.close();}catch(Exception ignored){}tun=null;}}
 public synchronized void stopEngine(){stopTunnel();if(torSession!=null){torSession.close();torSession=null;}if(psiphonSession!=null){psiphonSession.close();psiphonSession=null;}}
 @Override public void onRevoke(){controller.disconnect();monitorSoon();super.onRevoke();}
 @Override public void onDestroy(){vipChecks.shutdownNow();handler.removeCallbacks(monitor);handler.removeCallbacks(finishIdle);if(connectingWake.isHeld())connectingWake.release();try{unregisterReceiver(requests);}catch(Exception ignored){}try{connectivity.unregisterNetworkCallback(networkCallback);}catch(Exception ignored){}if(controller.ownsNativeService(this)&&controller.status!=VpnController.Status.IDLE&&controller.status!=VpnController.Status.ERROR)controller.disconnect();stopEngine();NativeVpnIpc.publish(this,controller,session);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
