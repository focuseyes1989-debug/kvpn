package com.kvpn.app;
import android.content.*;
import android.net.*;
import android.test.InstrumentationTestCase;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
/** User-authorized real-device connection checks; never grants VPN consent. */
@SuppressWarnings("deprecation")
public final class VpnConnectionDeviceTest extends InstrumentationTestCase {
 public void testJapanCommunity()throws Exception{checkConnection(true);}
 public void testAutoCommunity()throws Exception{checkConnection(true,true);}
 public void testWarp()throws Exception{checkConnection(false);}
 public void testSwitchJapanThenWarp()throws Exception{checkConnection(true);checkConnection(false);}
 public void testJapanViaWarpThenWarp()throws Exception{getInstrumentation().getTargetContext().getSharedPreferences("settings",0).edit().putBoolean("free_prefer_warp",true).commit();checkConnection(true);checkConnection(false);checkConnection(true);}
 private void checkConnection(boolean free)throws Exception{checkConnection(free,false);}
 private void checkConnection(boolean free,boolean automatic)throws Exception{
  Context c=getInstrumentation().getTargetContext();if(VpnService.prepare(c)!=null)fail("User must approve Android VPN permission first");
  var prefs=c.getSharedPreferences("settings",0);assertTrue("User terms consent required",prefs.getBoolean(free?"free_terms_accepted":"warp_terms_accepted",false));
  boolean previousTor=prefs.getBoolean("tor_mode",false),previous=prefs.getBoolean("free_vpn",false),previousAuto=prefs.getBoolean("free_auto",false),previousOutline=prefs.getBoolean("outline_mode",false),previousVless=prefs.getBoolean("vless_mode",false);String country=prefs.getString("free_country","JP");
  prefs.edit().putBoolean("tor_mode",false).putBoolean("free_vpn",free).putBoolean("outline_mode",false).putBoolean("vless_mode",false).putBoolean("free_auto",automatic).putString("free_country","JP").commit();
  getInstrumentation().runOnMainSync(()->c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));Thread.sleep(1000);
  VpnController vpn=((KApplication)c.getApplicationContext()).controller();
  try{
   getInstrumentation().runOnMainSync(()->{c.stopService(new Intent(c,free?TunnelService.class:FreeVpnService.class));if(free)vpn.connectRemoteFree();else c.startForegroundService(new Intent(c,TunnelService.class));});
   long until=android.os.SystemClock.elapsedRealtime()+(free?360000:240000);
   while(android.os.SystemClock.elapsedRealtime()<until){if(vpn.status==VpnController.Status.CONNECTED)break;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);android.os.Bundle result=new android.os.Bundle();result.putString("stream",vpn.status+" - "+vpn.message+"\n");getInstrumentation().sendStatus(0,result);Thread.sleep(3000);}
   assertEquals("Connection deadline: "+vpn.message,VpnController.Status.CONNECTED,vpn.status);
   Network tunnel=null;ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
   for(Network n:cm.getAllNetworks()){NetworkCapabilities caps=cm.getNetworkCapabilities(n);if(caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)){tunnel=n;break;}}
   assertNotNull("Android VPN network",tunnel);
   String trace=get(tunnel,"https://1.1.1.1/cdn-cgi/trace");
   if(free){if(automatic)assertTrue("Verified public VPN IP",java.util.Arrays.stream(trace.split("\n")).anyMatch(line->line.startsWith("ip=")&&GateDirectory.publicIp(line.substring(3).trim())));else assertTrue("Japan egress expected",trace.contains("loc=JP"));}else assertTrue("WARP trace expected",trace.contains("warp=on")||trace.contains("warp=plus"));
   get(tunnel,"https://example.com");assertTraffic(vpn);android.util.Log.i("KVPN_TEST",(free?(automatic?"Auto Free VPN":"Japan Free VPN"):"WARP")+" verified: VPN-bound trace and HTTPS 200");
  }finally{vpn.disconnect();long until=android.os.SystemClock.elapsedRealtime()+20000;while(vpn.status!=VpnController.Status.IDLE&&android.os.SystemClock.elapsedRealtime()<until)Thread.sleep(200);c.stopService(new Intent(c,free?FreeVpnService.class:TunnelService.class));prefs.edit().putBoolean("tor_mode",previousTor).putBoolean("free_vpn",previous).putBoolean("outline_mode",previousOutline).putBoolean("vless_mode",previousVless).putBoolean("free_auto",previousAuto).putString("free_country",country).commit();}
 }
 public void testLoadOutlineKeysViaWarp()throws Exception{
  Context c=getInstrumentation().getTargetContext();assertNull("User VPN approval required",VpnService.prepare(c));var prefs=c.getSharedPreferences("settings",0);assertTrue("User WARP consent required",prefs.getBoolean("warp_terms_accepted",false));
  boolean free=prefs.getBoolean("free_vpn",false),outline=prefs.getBoolean("outline_mode",false);VpnController vpn=((KApplication)c.getApplicationContext()).controller();prefs.edit().putBoolean("free_vpn",false).putBoolean("outline_mode",false).commit();
  try{getInstrumentation().runOnMainSync(()->{c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));c.stopService(new Intent(c,FreeVpnService.class));c.startForegroundService(new Intent(c,TunnelService.class));});
   long deadline=android.os.SystemClock.elapsedRealtime()+240000;while(android.os.SystemClock.elapsedRealtime()<deadline){if(vpn.status==VpnController.Status.CONNECTED)break;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);android.os.Bundle status=new android.os.Bundle();status.putString("stream",vpn.status+" - "+vpn.message+"\n");getInstrumentation().sendStatus(0,status);Thread.sleep(3000);}assertEquals(vpn.message,VpnController.Status.CONNECTED,vpn.status);
   OutlineProvider.Result result=OutlineProvider.load(c,true);assertEquals(3,result.servers.size());org.json.JSONObject cached=new org.json.JSONObject(new ProfileStore(c,"outline_public").load());assertEquals(3,cached.getJSONArray("keys").length());android.util.Log.i("KVPN_TEST","Provider public keys fetched through verified WARP and encrypted cache saved");
  }finally{vpn.disconnect();long until=android.os.SystemClock.elapsedRealtime()+20000;while(vpn.status!=VpnController.Status.IDLE&&android.os.SystemClock.elapsedRealtime()<until)Thread.sleep(200);c.stopService(new Intent(c,TunnelService.class));prefs.edit().putBoolean("free_vpn",free).putBoolean("outline_mode",outline).commit();}
 }
 public void testOutlineCacheReadable()throws Exception{
  Context c=getInstrumentation().getTargetContext();ProfileStore cache=new ProfileStore(c,"outline_public");assertTrue("Provider cache file exists",cache.exists());org.json.JSONObject saved=new org.json.JSONObject(cache.load());assertEquals(3,saved.getJSONArray("keys").length());
  android.os.Bundle status=new android.os.Bundle();status.putString("stream","Cache age seconds: "+((System.currentTimeMillis()-saved.getLong("time"))/1000)+"\n");getInstrumentation().sendStatus(0,status);
 }
 public void testOutlineViaWarp()throws Exception{
  var prefs=getInstrumentation().getTargetContext().getSharedPreferences("settings",0);boolean before=prefs.getBoolean("outline_prefer_warp",false),passed=false;prefs.edit().putBoolean("outline_prefer_warp",true).commit();try{testOutlineProvider();passed=true;}finally{if(!passed)prefs.edit().putBoolean("outline_prefer_warp",before).commit();}
 }
 public void testOutlineProvider()throws Exception{
  Context c=getInstrumentation().getTargetContext();assertNull("User VPN approval required",VpnService.prepare(c));var prefs=c.getSharedPreferences("settings",0);assertTrue("User must accept VPNBook provider consent first",prefs.getBoolean("outline_terms_accepted",false));
  boolean free=prefs.getBoolean("free_vpn",false),outline=prefs.getBoolean("outline_mode",false),vless=prefs.getBoolean("vless_mode",false),tor=prefs.getBoolean("tor_mode",false);String chosen=prefs.getString("outline_server","AUTO");
  VpnController vpn=((KApplication)c.getApplicationContext()).controller();prefs.edit().putBoolean("tor_mode",false).putBoolean("free_vpn",true).putBoolean("outline_mode",true).putBoolean("vless_mode",false).putString("outline_server","AUTO").commit();
  try{
   getInstrumentation().runOnMainSync(()->{c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));c.stopService(new Intent(c,TunnelService.class));vpn.connectRemoteFree();});
   long deadline=android.os.SystemClock.elapsedRealtime()+300000;while(android.os.SystemClock.elapsedRealtime()<deadline){if(vpn.status==VpnController.Status.CONNECTED)break;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);android.os.Bundle status=new android.os.Bundle();status.putString("stream",vpn.status+" - "+vpn.message+"\n");getInstrumentation().sendStatus(0,status);Thread.sleep(3000);}
   assertEquals(vpn.message,VpnController.Status.CONNECTED,vpn.status);Network tunnel=null;ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
   for(Network n:cm.getAllNetworks()){NetworkCapabilities caps=cm.getNetworkCapabilities(n);if(caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)){tunnel=n;break;}}assertNotNull(tunnel);
   String trace=get(tunnel,"https://1.1.1.1/cdn-cgi/trace");assertTrue(java.util.Arrays.stream(trace.split("\n")).anyMatch(line->line.startsWith("ip=")&&GateDirectory.publicIp(line.substring(3).trim())));assertTrue("Provider country expected",trace.contains("loc=PL")||trace.contains("loc=CA"));get(tunnel,"https://example.com");assertTraffic(vpn);OutlineProvider.Result refreshed=OutlineProvider.load(c,true);assertEquals(3,refreshed.servers.size());android.util.Log.i("KVPN_TEST","Shadowsocks verified: provider country, VPN-bound HTTPS 200 and live key refresh");
  }finally{vpn.disconnect();long until=android.os.SystemClock.elapsedRealtime()+20000;while(vpn.status!=VpnController.Status.IDLE&&android.os.SystemClock.elapsedRealtime()<until)Thread.sleep(200);c.stopService(new Intent(c,FreeVpnService.class));prefs.edit().putBoolean("tor_mode",tor).putBoolean("free_vpn",free).putBoolean("outline_mode",outline).putBoolean("vless_mode",vless).putString("outline_server",chosen).commit();}
 }
 private void assertTraffic(VpnController vpn)throws Exception{long until=android.os.SystemClock.elapsedRealtime()+8000;while((vpn.rx<=0||vpn.tx<=0)&&android.os.SystemClock.elapsedRealtime()<until){if(vpn.freeMode())vpn.refreshRemote();else vpn.updateStatistics();Thread.sleep(250);}assertTrue("Downloaded bytes must reach UI",vpn.rx>0);assertTrue("Uploaded bytes must reach UI",vpn.tx>0);android.os.Bundle b=new android.os.Bundle();b.putString("stream","Traffic bytes: down="+vpn.rx+", up="+vpn.tx+"\n");getInstrumentation().sendStatus(0,b);}
 private String get(Network network,String url)throws Exception{HttpsURLConnection connection=(HttpsURLConnection)network.openConnection(new URL(url),java.net.Proxy.NO_PROXY);connection.setConnectTimeout(10000);connection.setReadTimeout(10000);try(InputStream in=connection.getInputStream()){assertEquals(200,connection.getResponseCode());return new String(Streams.read(in,32768),StandardCharsets.UTF_8);}finally{connection.disconnect();}}
}
