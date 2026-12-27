package com.kvpn.app;
import android.app.Dialog;
import android.content.*;
import android.net.*;
import android.os.*;
import android.test.InstrumentationTestCase;
import android.view.*;
import android.widget.TextView;

/** Imports only the owner's temporary per-device profile; never accepts consent. */
@SuppressWarnings("deprecation") public class PsiphonDeviceTest extends InstrumentationTestCase {
 public void testPrivatePsiphonConnection()throws Exception {
  Context c=getInstrumentation().getTargetContext();assertNull("Existing VPN approval required",VpnService.prepare(c));
  var monitor=getInstrumentation().addMonitor(MainActivity.class.getName(),null,false);
  getInstrumentation().runOnMainSync(()->c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK)));
  report("Waiting for K VPN foreground");MainActivity activity=(MainActivity)monitor.waitForActivityWithTimeout(120000);getInstrumentation().removeMonitor(monitor);assertNotNull(activity);
  VpnController vpn=((KApplication)c.getApplicationContext()).controller();String original=vpn.store.load();
  String profile;try(var fd=getInstrumentation().getUiAutomation().executeShellCommand("cat /data/local/tmp/kvpn-psiphon-test.json");var in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){profile=new String(Streams.read(in,65537),java.nio.charset.StandardCharsets.UTF_8);}
  var parsed=PsiphonProfile.parse(profile);
  try {
   vpn.disconnect();waitState(vpn,VpnController.Status.IDLE,20000);
   getInstrumentation().runOnMainSync(()->{try{
    new ProfileStore(c,"psiphon_private").save(profile);
    var page=MainActivity.class.getDeclaredMethod("vipPage");page.setAccessible(true);page.invoke(activity);
    var field=MainActivity.class.getDeclaredField("networkPicker");field.setAccessible(true);Dialog dialog=(Dialog)field.get(activity);
    View use=find(dialog.getWindow().getDecorView(),"Use Psiphon");assertNotNull(use);use.performClick();
    var toggle=MainActivity.class.getDeclaredMethod("toggle");toggle.setAccessible(true);toggle.invoke(activity);
   }catch(Exception e){throw new RuntimeException(e);}});
   report("Private Psiphon profile imported; waiting for user's Agree & connect");
   long until=SystemClock.elapsedRealtime()+120000;while(!c.getSharedPreferences("settings",0).getBoolean("psiphon_terms",false)&&SystemClock.elapsedRealtime()<until)Thread.sleep(250);
   assertTrue("User must accept the private server notice",c.getSharedPreferences("settings",0).getBoolean("psiphon_terms",false));
   waitState(vpn,VpnController.Status.CONNECTED,90000);assertTrue(vpn.psiphonMode());assertFalse(vpn.autoMode());
   Network owned=null;ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);for(Network n:cm.getAllNetworks()){LinkProperties links=cm.getLinkProperties(n);if(links!=null)for(LinkAddress a:links.getLinkAddresses())if(a.getAddress().getHostAddress().equals("172.29.91.1"))owned=n;}assertNotNull(owned);
   assertEquals(parsed.host,get(owned,"https://api.ipify.org").trim());get(owned,"https://example.com/");
   getInstrumentation().runOnMainSync(()->{try{for(String name:new String[]{"route","exitLocation"}){var field=MainActivity.class.getDeclaredField(name);field.setAccessible(true);assertFalse("Private server IP hidden in "+name,((TextView)field.get(activity)).getText().toString().contains(parsed.host));}}catch(Exception e){throw new RuntimeException(e);}});
   assertEquals("Existing WARP profile retained",original,vpn.store.load());report("Private Psiphon: expected VPS exit and HTTPS verified; UI IP hidden; original WARP profile retained");
  }finally{vpn.disconnect();waitState(vpn,VpnController.Status.IDLE,25000);}
 }
 public void testReconnectAndTraffic()throws Exception{
  Context c=getInstrumentation().getTargetContext();assertNull(VpnService.prepare(c));assertTrue("User Psiphon consent required",c.getSharedPreferences("settings",0).getBoolean("psiphon_terms",false));
  VpnController vpn=((KApplication)c.getApplicationContext()).controller();assertTrue(vpn.psiphonMode());PsiphonProfile profile=PsiphonProfile.parse(new ProfileStore(c,"psiphon_private").load());
  getInstrumentation().runOnMainSync(()->c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
  boolean success=false;
  try{for(int round=0;round<2;round++){
   vpn.disconnect();waitState(vpn,VpnController.Status.IDLE,25000);Thread.sleep(1000);long started=SystemClock.elapsedRealtime();
   getInstrumentation().runOnMainSync(()->vpn.connectRemoteFree());waitState(vpn,VpnController.Status.CONNECTED,90000);
   report("Psiphon connection "+(round+1)+": "+(SystemClock.elapsedRealtime()-started)+" ms");
   Network owned=null;ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);for(Network n:cm.getAllNetworks()){LinkProperties links=cm.getLinkProperties(n);if(links!=null)for(LinkAddress a:links.getLinkAddresses())if(a.getAddress().getHostAddress().equals("172.29.91.1"))owned=n;}assertNotNull("K VPN tunnel",owned);
   assertEquals("Expected private exit",profile.host,get(owned,"https://api.ipify.org").trim());get(owned,"https://example.com/");
   long until=SystemClock.elapsedRealtime()+10000;while((vpn.rx<=0||vpn.tx<=0)&&SystemClock.elapsedRealtime()<until){vpn.refreshRemote();Thread.sleep(250);}assertTrue("Download counter",vpn.rx>0);assertTrue("Upload counter",vpn.tx>0);report("Live counters: down="+vpn.rx+", up="+vpn.tx);
  }success=true;report("Psiphon disconnect/reconnect and traffic verified; left Connected");}finally{if(!success)vpn.disconnect();}
 }
 private String get(Network network,String url)throws Exception{var connection=(javax.net.ssl.HttpsURLConnection)network.openConnection(new java.net.URL(url),java.net.Proxy.NO_PROXY);connection.setConnectTimeout(12000);connection.setReadTimeout(12000);try(var in=connection.getInputStream()){return new String(Streams.read(in,65536),java.nio.charset.StandardCharsets.UTF_8);}finally{connection.disconnect();}}
 private void waitState(VpnController vpn,VpnController.Status state,long timeout)throws Exception{long until=SystemClock.elapsedRealtime()+timeout;while(SystemClock.elapsedRealtime()<until){vpn.refreshRemote();if(vpn.status==state)return;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);Thread.sleep(250);}assertEquals(vpn.message,state,vpn.status);}
 private View find(View view,String text){if(text.equals(view.getContentDescription()))return view;if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){View match=find(group.getChildAt(i),text);if(match!=null)return match;}return null;}
 private void report(String text){Bundle b=new Bundle();b.putString("stream",text+"\n");getInstrumentation().sendStatus(0,b);}
}
