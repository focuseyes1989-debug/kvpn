package com.kvpn.app;

import android.content.*;
import android.net.*;
import android.os.*;
import android.test.InstrumentationTestCase;
import javax.net.ssl.HttpsURLConnection;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** User starts Tor and accepts its notice; this check never accepts permissions. */
@SuppressWarnings("deprecation")
public final class TorConnectionDeviceTest extends InstrumentationTestCase {
 public void testReconnectTor()throws Exception{
  testVerifyActiveTor();Context c=getInstrumentation().getTargetContext();VpnController vpn=((KApplication)c.getApplicationContext()).controller();vpn.disconnect();
  long until=SystemClock.elapsedRealtime()+20000;while(vpn.status!=VpnController.Status.IDLE&&SystemClock.elapsedRealtime()<until){vpn.refreshRemote();Thread.sleep(250);}assertEquals("Tor must disconnect cleanly",VpnController.Status.IDLE,vpn.status);
  Thread.sleep(1500);ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
  for(Network n:cm.getAllNetworks()){LinkProperties links=cm.getLinkProperties(n);if(links!=null)for(LinkAddress a:links.getLinkAddresses())assertFalse("Tor TUN must be removed",a.getAddress().getHostAddress().equals("172.29.91.1"));}
  testVerifyActiveTor();
 }
 public void testTorViaWarp()throws Exception{getInstrumentation().waitForIdleSync();Context c=getInstrumentation().getTargetContext();var prefs=c.getSharedPreferences("settings",0);assertTrue("Existing WARP consent required",prefs.getBoolean("warp_terms_accepted",false));boolean before=prefs.getBoolean("tor_prefer_warp",false),passed=false;prefs.edit().putBoolean("tor_prefer_warp",true).commit();try{testVerifyActiveTor();assertTrue("WARP transport must be active",((KApplication)c.getApplicationContext()).controller().usingWarpTransport);passed=true;}finally{if(!passed)prefs.edit().putBoolean("tor_prefer_warp",before).commit();}}
 public void testVerifyActiveTor()throws Exception{
  getInstrumentation().waitForIdleSync();Context c=getInstrumentation().getTargetContext();getInstrumentation().runOnMainSync(()->c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));VpnController vpn=((KApplication)c.getApplicationContext()).controller();
  assertTrue("Choose Tor in the app first",vpn.torMode());assertTrue("Accept the Tor notice in the app first",c.getSharedPreferences("settings",0).getBoolean("tor_terms_accepted",false));assertNull("Android VPN permission required",VpnService.prepare(c));
  getInstrumentation().runOnMainSync(()->vpn.connectRemoteFree());
  long until=SystemClock.elapsedRealtime()+280000;
  while(SystemClock.elapsedRealtime()<until){vpn.refreshRemote();if(vpn.status==VpnController.Status.CONNECTED)break;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);Bundle b=new Bundle();b.putString("stream",vpn.status+" - "+vpn.message+"\n");getInstrumentation().sendStatus(0,b);Thread.sleep(2000);}
  assertEquals(vpn.message,VpnController.Status.CONNECTED,vpn.status);assertEquals("Tor verified",vpn.verification);
  ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);Network tunnel=null;
  for(Network n:cm.getAllNetworks()){NetworkCapabilities caps=cm.getNetworkCapabilities(n);LinkProperties links=cm.getLinkProperties(n);if(caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)||links==null)continue;for(LinkAddress a:links.getLinkAddresses())if(a.getAddress().getHostAddress().equals("172.29.91.1"))tunnel=n;}
  assertNotNull("Owned VPN network required",tunnel);org.json.JSONObject result=new org.json.JSONObject(get(tunnel,"https://check.torproject.org/api/ip"));assertTrue("Official checker must identify a Tor exit",result.getBoolean("IsTor"));get(tunnel,"https://example.com/");
  until=SystemClock.elapsedRealtime()+8000;while((vpn.rx<=0||vpn.tx<=0)&&SystemClock.elapsedRealtime()<until){vpn.refreshRemote();Thread.sleep(250);}assertTrue(vpn.rx>0);assertTrue(vpn.tx>0);
  Bundle b=new Bundle();b.putString("stream","Tor exit verified, VPN-bound HTTPS 200 and traffic counters received\n");getInstrumentation().sendStatus(0,b);
 }
 private String get(Network network,String url)throws Exception{HttpsURLConnection c=(HttpsURLConnection)network.openConnection(new URL(url),java.net.Proxy.NO_PROXY);c.setConnectTimeout(15000);c.setReadTimeout(15000);try(InputStream in=c.getInputStream()){assertEquals(200,c.getResponseCode());return new String(Streams.read(in,32768),StandardCharsets.UTF_8);}finally{c.disconnect();}}
}
