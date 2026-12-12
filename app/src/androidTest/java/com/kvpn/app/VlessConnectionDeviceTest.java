package com.kvpn.app;
import android.test.InstrumentationTestCase;
import android.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Verifies a connection started through the normal app consent flow. */
public final class VlessConnectionDeviceTest extends InstrumentationTestCase {
 public void testVerifyPublicSingapore()throws Exception{var c=getInstrumentation().getTargetContext();var vpn=((KApplication)c.getApplicationContext()).controller();assertTrue(vpn.publicVlessMode());assertEquals("SG",vpn.vlessCountry());testVerifyActiveVless();}
 public void testVerifyPublicAuto()throws Exception{var c=getInstrumentation().getTargetContext();var vpn=((KApplication)c.getApplicationContext()).controller();assertTrue(vpn.publicVlessMode());assertEquals("AUTO",vpn.vlessCountry());testVerifyActiveVless();}
 public void testVerifyActiveVless()throws Exception{
  var c=getInstrumentation().getTargetContext();var vpn=((KApplication)c.getApplicationContext()).controller();var prefs=c.getSharedPreferences("settings",0);
  assertTrue("Select VLESS first",vpn.vlessMode());assertTrue("Accept the server notice in the UI first",prefs.getBoolean(vpn.publicVlessMode()?"vless_public_terms":"vless_terms_accepted",false));assertNull("Android VPN approval required",VpnService.prepare(c));
  try{getInstrumentation().runOnMainSync(()->{c.startActivity(new android.content.Intent(c,MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));c.stopService(new android.content.Intent(c,TunnelService.class));vpn.connectRemoteFree();});long until=android.os.SystemClock.elapsedRealtime()+80000;while(android.os.SystemClock.elapsedRealtime()<until){if(vpn.status==VpnController.Status.CONNECTED)break;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);vpn.refreshRemote();Thread.sleep(1000);}
   assertEquals(vpn.message,VpnController.Status.CONNECTED,vpn.status);Network tunnel=null;ConnectivityManager cm=(ConnectivityManager)c.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
   for(Network n:cm.getAllNetworks()){NetworkCapabilities caps=cm.getNetworkCapabilities(n);LinkProperties links=cm.getLinkProperties(n);boolean ours=false;if(links!=null)for(LinkAddress a:links.getLinkAddresses())if(a.getAddress().getHostAddress().equals("172.29.91.1"))ours=true;if(ours&&caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)){tunnel=n;break;}}assertNotNull("Owned VPN required",tunnel);
   String trace=get(tunnel,"https://1.1.1.1/cdn-cgi/trace"),country="";assertTrue(java.util.Arrays.stream(trace.split("\n")).anyMatch(line->line.startsWith("ip=")&&GateDirectory.publicIp(line.substring(3).trim())));for(String line:trace.split("\n"))if(line.startsWith("loc="))country=line.substring(4).trim();assertTrue(java.util.Arrays.asList(java.util.Locale.getISOCountries()).contains(country));get(tunnel,"https://example.com");long sampleUntil=android.os.SystemClock.elapsedRealtime()+8000;while((vpn.rx<=0||vpn.tx<=0)&&android.os.SystemClock.elapsedRealtime()<sampleUntil){vpn.refreshRemote();Thread.sleep(250);}assertTrue("Native download bytes must reach the UI",vpn.rx>0);assertTrue("Native upload bytes must reach the UI",vpn.tx>0);android.os.Bundle result=new android.os.Bundle();result.putString("stream","Verified VLESS VPN-bound HTTPS, country="+country+"\n");getInstrumentation().sendStatus(0,result);
  }finally{vpn.disconnect();long until=android.os.SystemClock.elapsedRealtime()+20000;while(vpn.status!=VpnController.Status.IDLE&&android.os.SystemClock.elapsedRealtime()<until)Thread.sleep(200);}
 }
 private String get(Network network,String url)throws Exception{HttpsURLConnection c=(HttpsURLConnection)network.openConnection(new URL(url),java.net.Proxy.NO_PROXY);c.setConnectTimeout(10000);c.setReadTimeout(10000);try(InputStream in=c.getInputStream()){assertEquals(200,c.getResponseCode());return new String(Streams.read(in,32768),StandardCharsets.UTF_8);}finally{c.disconnect();}}
}
