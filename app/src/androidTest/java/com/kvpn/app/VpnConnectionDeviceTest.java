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
  boolean previous=prefs.getBoolean("free_vpn",false),previousAuto=prefs.getBoolean("free_auto",false);String country=prefs.getString("free_country","JP");
  prefs.edit().putBoolean("free_vpn",free).putBoolean("free_auto",automatic).putString("free_country","JP").commit();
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
   get(tunnel,"https://example.com");android.util.Log.i("KVPN_TEST",(free?(automatic?"Auto Free VPN":"Japan Free VPN"):"WARP")+" verified: VPN-bound trace and HTTPS 200");
  }finally{vpn.disconnect();long until=android.os.SystemClock.elapsedRealtime()+20000;while(vpn.status!=VpnController.Status.IDLE&&android.os.SystemClock.elapsedRealtime()<until)Thread.sleep(200);c.stopService(new Intent(c,free?FreeVpnService.class:TunnelService.class));prefs.edit().putBoolean("free_vpn",previous).putBoolean("free_auto",previousAuto).putString("free_country",country).commit();}
 }
 private String get(Network network,String url)throws Exception{HttpsURLConnection connection=(HttpsURLConnection)network.openConnection(new URL(url),java.net.Proxy.NO_PROXY);connection.setConnectTimeout(10000);connection.setReadTimeout(10000);try(InputStream in=connection.getInputStream()){assertEquals(200,connection.getResponseCode());return new String(Streams.read(in,32768),StandardCharsets.UTF_8);}finally{connection.disconnect();}}
}
