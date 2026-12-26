package com.kvpn.app;
import android.test.InstrumentationTestCase;
import android.content.*;import android.net.*;import android.os.*;
import java.net.*;import java.util.Locale;
@SuppressWarnings("deprecation") public class PrivateUdpBenchmarkTest extends InstrumentationTestCase {
 void report(String s){Bundle b=new Bundle();b.putString("stream",s+"\n");getInstrumentation().sendStatus(0,b);}
 void idle(VpnController v)throws Exception{getInstrumentation().runOnMainSync(v::disconnect);long end=SystemClock.elapsedRealtime()+25000;while(SystemClock.elapsedRealtime()<end){v.refreshRemote();if(v.status==VpnController.Status.IDLE)return;Thread.sleep(250);}fail("Disconnect deadline");}
 public void testReconnectAndSpeed()throws Exception{
  Context c=getInstrumentation().getTargetContext();var monitor=getInstrumentation().addMonitor(MainActivity.class.getName(),null,false);
  getInstrumentation().runOnMainSync(()->c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK)));
  report("Waiting for K VPN foreground");assertNotNull(monitor.waitForActivityWithTimeout(120000));getInstrumentation().removeMonitor(monitor);
  VpnController v=((KApplication)c.getApplicationContext()).controller();assertTrue("Private UDP must be selected",v.privateOpenVpnMode());assertTrue("Existing consent required",c.getSharedPreferences("settings",0).getBoolean("private_openvpn_terms",false));assertNull(VpnService.prepare(c));String original=v.store.load();int passed=0;
  try{for(int i=1;i<=3;i++){idle(v);Thread.sleep(2000);long start=SystemClock.elapsedRealtime();getInstrumentation().runOnMainSync(v::connectRemoteFree);long end=start+80000;
   while(SystemClock.elapsedRealtime()<end){v.refreshRemote();if(v.status==VpnController.Status.CONNECTED||v.status==VpnController.Status.ERROR)break;Thread.sleep(250);}
   if(v.status!=VpnController.Status.CONNECTED){report("ROUND "+i+" FAILED after "+(SystemClock.elapsedRealtime()-start)+"ms: "+v.message);continue;}
   passed++;report("ROUND "+i+" CONNECTED "+(SystemClock.elapsedRealtime()-start)+"ms");
   ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);Network owned=null;for(Network n:cm.getAllNetworks()){LinkProperties lp=cm.getLinkProperties(n);if(lp!=null)for(LinkAddress a:lp.getLinkAddresses())if("172.29.91.1".equals(a.getAddress().getHostAddress()))owned=n;}assertNotNull(owned);final Network net=owned;
   try(InternetSpeedTest speed=new InternetSpeedTest(url->(HttpURLConnection)net.openConnection(url,java.net.Proxy.NO_PROXY),()->v.status==VpnController.Status.CONNECTED)){
    var r=speed.run((phase,percent,result,bytes)->{});report(String.format(Locale.US,"ROUND %d SPEED down=%.3fMbps up=%.3fMbps https=%.1fms",i,r.downloadMbps,r.uploadMbps,r.latencyMs));
   }catch(Exception e){report("ROUND "+i+" SPEED FAILED: "+e.getClass().getSimpleName());}
  }report("RECONNECT SUMMARY "+passed+"/3; original WARP retained="+original.equals(v.store.load()));assertEquals(original,v.store.load());assertEquals("All reconnect attempts must verify",3,passed);
  }finally{idle(v);}
 }
}

