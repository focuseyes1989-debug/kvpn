package com.kvpn.app;
import android.content.*;
import android.os.*;
import java.util.UUID;
/** Signature-protected app-internal messages; no profile or private key crosses IPC. */
final class NativeVpnIpc {
 static final String STATE="com.kvpn.app.NATIVE_STATE",CONNECT="com.kvpn.app.NATIVE_CONNECT",REQUEST="com.kvpn.app.NATIVE_REQUEST";
 static final String PERMISSION="com.kvpn.app.permission.INTERNAL_VPN";
 private static volatile boolean observing;
 static void observe(Context c,boolean visible){observing=visible;c.sendBroadcast(new Intent(REQUEST).setPackage(c.getPackageName()).putExtra("ui_visible",visible),PERMISSION);}
 static void register(Context c,VpnController controller){
  c.registerReceiver(new BroadcastReceiver(){public void onReceive(Context ignored,Intent intent){controller.acceptNativeState(intent);}},new IntentFilter(STATE),PERMISSION,null,Build.VERSION.SDK_INT>=33?Context.RECEIVER_NOT_EXPORTED:0);
  request(c);
 }
 static String start(Context c){
  var p=c.getSharedPreferences("settings",0);String session=UUID.randomUUID().toString();boolean privateUdp=p.getBoolean("private_openvpn",false)&&p.getBoolean("free_vpn",false)&&!p.getBoolean("dns_only",false)&&!p.getBoolean("tor_mode",false)&&!p.getBoolean("vless_mode",false)&&!p.getBoolean("outline_mode",false);
  Intent i=new Intent(c,FreeVpnService.class).putExtra("psiphon_managed",p.getBoolean("psiphon_managed",false)).putExtra("psiphon",p.getBoolean("psiphon_mode",false)).putExtra("psiphon_consent",p.getBoolean("psiphon_terms",false)).putExtra("auto_mode",p.getBoolean("auto_mode",false)&&!p.getBoolean("free_vpn",false)).putExtra("auto_consent",p.getBoolean("auto_terms_accepted",false)).putExtra("managed_openvpn",p.getBoolean("managed_openvpn",false)).putExtra("private_openvpn",privateUdp).putExtra("private_openvpn_consent",p.getBoolean("private_openvpn_terms",false)).setAction(CONNECT).putExtra("warp",!p.getBoolean("free_vpn",false)).putExtra("auto_endpoint",p.getBoolean("auto_endpoint",true)).putExtra("imported",!new ProfileRepository(c).usingDefault()).putExtra("dns_only",p.getBoolean("free_vpn",false)&&p.getBoolean("dns_only",false)).putExtra("session",session).putExtra("country",p.getString("free_country","JP")).putExtra("auto",p.getBoolean("free_auto",false)).putExtra("tor",p.getBoolean("tor_mode",false)).putExtra("tor_consent",p.getBoolean("tor_terms_accepted",false)).putExtra("tor_prefer_warp",p.getBoolean("tor_prefer_warp",false)).putExtra("vless",p.getBoolean("vless_mode",false)).putExtra("vip",p.getBoolean("vip_mode",false)).putExtra("lightway",p.getBoolean("lightway_mode",false)).putExtra("vless_public",p.getBoolean("vless_public_mode",false)).putExtra("vless_country",p.getString("vless_country","AUTO")).putExtra("vless_consent",p.getBoolean((p.getBoolean("auto_mode",false)&&!p.getBoolean("free_vpn",false))||p.getBoolean("vless_public_mode",false)?"vless_public_terms":"vless_terms_accepted",false)).putExtra("outline",p.getBoolean("outline_mode",false)).putExtra("outline_prefer_warp",p.getBoolean("outline_prefer_warp",false)).putExtra("outline_consent",p.getBoolean("outline_terms_accepted",false)).putExtra("outline_server",p.getString("outline_server","AUTO")).putExtra("free_consent",p.getBoolean("free_terms_accepted",false)).putExtra("warp_consent",p.getBoolean("warp_terms_accepted",false)).putExtra("prefer_warp",p.getBoolean("free_prefer_warp",false));
  i.putExtra(GateTransport.KEY,p.getString(GateTransport.KEY,"AUTO"));
  i.putExtra("ui_visible",observing);c.startForegroundService(i);return session;
 }
 static void stop(Context c,String session){c.startService(new Intent(c,FreeVpnService.class).setAction(TunnelService.STOP).putExtra("session",session));}
 static void request(Context c){c.sendBroadcast(new Intent(REQUEST).setPackage(c.getPackageName()),PERMISSION);}
 static void publish(Context c,VpnController v,String session){
  Intent i=new Intent(STATE).setPackage(c.getPackageName()).putExtra("session",session).putExtra("state",v.status.name()).putExtra("message",v.message).putExtra("endpoint",v.endpoint).putExtra("location",v.exitLocation).putExtra("ip",v.exitIp).putExtra("verified",v.verification).putExtra("rx",v.rx).putExtra("tx",v.tx).putExtra("connected",v.connectedAt).putExtra("warp_transport",v.usingWarpTransport).putExtra("auto_reality",v.autoUsingReality);
  c.sendBroadcast(i,PERMISSION);
 }
}
