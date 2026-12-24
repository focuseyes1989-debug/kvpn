package com.kvpn.app;
import android.test.InstrumentationTestCase;
import android.content.*;import android.net.*;import android.os.*;
import java.net.*;import java.util.Locale;
/** Explicit transport benchmark. Uses existing consent and restores preferences. */
@SuppressWarnings("deprecation")
public final class TorSpeedDeviceTest extends InstrumentationTestCase {
 public void testDirect()throws Exception{measure(false);}
 public void testViaWarp()throws Exception{measure(true);}
 private void report(String text){Bundle b=new Bundle();b.putString("stream",text+"\n");getInstrumentation().sendStatus(0,b);}
 private void measure(boolean warp)throws Exception{
  Context c=getInstrumentation().getTargetContext();getInstrumentation().runOnMainSync(()->c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));Thread.sleep(1500);VpnController vpn=((KApplication)c.getApplicationContext()).controller();assertNotNull(vpn);
  var p=c.getSharedPreferences("settings",0);assertTrue("Choose Tor first",vpn.torMode());assertTrue("Tor consent required",p.getBoolean("tor_terms_accepted",false));assertNull("Android VPN permission required",VpnService.prepare(c));
  boolean consent=p.getBoolean("warp_terms_accepted",false),prefer=p.getBoolean("tor_prefer_warp",false);if(warp)assertTrue("Existing WARP consent required",consent);
  try{
   vpn.disconnect();long stop=SystemClock.elapsedRealtime()+15000;while(vpn.status!=VpnController.Status.IDLE&&SystemClock.elapsedRealtime()<stop){vpn.refreshRemote();Thread.sleep(250);}
   assertEquals(VpnController.Status.IDLE,vpn.status);
   p.edit().putBoolean("tor_prefer_warp",warp).putBoolean("warp_terms_accepted",warp&&consent).commit();
   getInstrumentation().runOnMainSync(vpn::connectRemoteFree);
   // NativeVpnIpc captured the test transport; restore the user's consent immediately.
   p.edit().putBoolean("warp_terms_accepted",consent).commit();
   long start=SystemClock.elapsedRealtime(),until=start+(warp?210000:130000);String last="";
   while(SystemClock.elapsedRealtime()<until){vpn.refreshRemote();if(vpn.status==VpnController.Status.CONNECTED)break;if(vpn.status==VpnController.Status.ERROR){report((warp?"WARP":"DIRECT")+" UNAVAILABLE: "+vpn.message);return;}if(!last.equals(vpn.message)){last=vpn.message;report((warp?"WARP":"DIRECT")+" "+last);}Thread.sleep(1000);}
   assertEquals(vpn.message,VpnController.Status.CONNECTED,vpn.status);assertEquals("Transport must match benchmark",warp,vpn.usingWarpTransport);assertEquals("Tor verified",vpn.verification);
   ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);Network owned=null;for(Network n:cm.getAllNetworks()){LinkProperties links=cm.getLinkProperties(n);if(links!=null)for(LinkAddress address:links.getLinkAddresses())if("172.29.91.1".equals(address.getAddress().getHostAddress()))owned=n;}assertNotNull(owned);final Network network=owned;
   report((warp?"WARP":"DIRECT")+" CONNECTED after "+(SystemClock.elapsedRealtime()-start)+"ms; 8MiB down / 512KiB up");
   try(InternetSpeedTest speed=new InternetSpeedTest(url->(HttpURLConnection)network.openConnection(url,java.net.Proxy.NO_PROXY),()->vpn.status==VpnController.Status.CONNECTED&&vpn.usingWarpTransport==warp)){
    InternetSpeedTest.Result r=speed.run((phase,percent,result,bytes)->{});report(String.format(Locale.US,"%s RESULT download=%.3fMbps upload=%.3fMbps https=%.1fms",warp?"WARP":"DIRECT",r.downloadMbps,r.uploadMbps,r.latencyMs));
   }
  }finally{getInstrumentation().runOnMainSync(vpn::disconnect);p.edit().putBoolean("warp_terms_accepted",consent).putBoolean("tor_prefer_warp",prefer).commit();}
 }
}

