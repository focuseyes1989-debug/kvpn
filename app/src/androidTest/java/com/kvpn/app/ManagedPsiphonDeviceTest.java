package com.kvpn.app;
import android.app.Dialog;
import android.content.*;
import android.net.*;
import android.os.*;
import android.test.InstrumentationTestCase;
import android.view.*;
import android.widget.TextView;

/** Imports only the owner's temporary per-device profile; never accepts consent. */
@SuppressWarnings("deprecation") public class ManagedPsiphonDeviceTest extends InstrumentationTestCase {
 public void testManagedPsiphonConnection()throws Exception {
  Context c=getInstrumentation().getTargetContext();assertNull("Existing VPN approval required",VpnService.prepare(c));
  var monitor=getInstrumentation().addMonitor(MainActivity.class.getName(),null,false);
  getInstrumentation().runOnMainSync(()->c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK)));
  report("Waiting for K VPN foreground");MainActivity activity=(MainActivity)monitor.waitForActivityWithTimeout(120000);getInstrumentation().removeMonitor(monitor);assertNotNull(activity);
  VpnController vpn=((KApplication)c.getApplicationContext()).controller();String original=vpn.store.load();boolean consent=c.getSharedPreferences("settings",0).getBoolean("psiphon_terms",false);
  String profile;try(var fd=getInstrumentation().getUiAutomation().executeShellCommand("cat /data/local/tmp/kvpn-managed-activation.txt");var in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){profile=new String(Streams.read(in,65537),java.nio.charset.StandardCharsets.UTF_8);}
  var account=new com.kvpn.vip.DeviceVip(c,"device-psiphon").activate(profile.trim(),"client",null);var parsed=PsiphonProfile.parse(account.getJSONObject("psiphon").getString("entry"));assertEquals("psiphon",account.getJSONObject("license").getString("protocol"));report("Managed Psiphon activated to this installation");
  try {
   vpn.disconnect();waitState(vpn,VpnController.Status.IDLE,20000);
   getInstrumentation().runOnMainSync(()->{try{
    var select=MainActivity.class.getDeclaredMethod("selectManagedPsiphon");select.setAccessible(true);select.invoke(activity);if(consent)c.getSharedPreferences("settings",0).edit().putBoolean("psiphon_terms",true).commit();var render=MainActivity.class.getDeclaredMethod("render");render.setAccessible(true);render.invoke(activity);
    var toggle=MainActivity.class.getDeclaredMethod("toggle");toggle.setAccessible(true);toggle.invoke(activity);
   }catch(Exception e){throw new RuntimeException(e);}});
   report("Private Psiphon profile imported; waiting for user's Agree & connect");
   long until=SystemClock.elapsedRealtime()+120000;while(!c.getSharedPreferences("settings",0).getBoolean("psiphon_terms",false)&&SystemClock.elapsedRealtime()<until)Thread.sleep(250);
   assertTrue("User must accept the private server notice",c.getSharedPreferences("settings",0).getBoolean("psiphon_terms",false));
   waitState(vpn,VpnController.Status.CONNECTED,90000);assertTrue(vpn.managedPsiphonMode());assertFalse(vpn.autoMode());
   Network owned=null;ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);for(Network n:cm.getAllNetworks()){LinkProperties links=cm.getLinkProperties(n);if(links!=null)for(LinkAddress a:links.getLinkAddresses())if(a.getAddress().getHostAddress().equals("172.29.91.1"))owned=n;}assertNotNull(owned);
   assertEquals(parsed.host,get(owned,"https://api.ipify.org").trim());get(owned,"https://example.com/");
   getInstrumentation().runOnMainSync(()->{try{for(String name:new String[]{"route","exitLocation"}){var field=MainActivity.class.getDeclaredField(name);field.setAccessible(true);assertFalse("Private server IP hidden in "+name,((TextView)field.get(activity)).getText().toString().contains(parsed.host));}}catch(Exception e){throw new RuntimeException(e);}});
   assertEquals("Existing WARP profile retained",original,vpn.store.load());report("Managed Psiphon connected: expected exit, HTTPS and original WARP profile verified; awaiting quota test");
   long deadline=SystemClock.elapsedRealtime()+150000;boolean quota=false;
   while(SystemClock.elapsedRealtime()<deadline){try{get(owned,"https://example.com/");}catch(Exception ignored){}vpn.refreshRemote();try{var updated=new com.kvpn.vip.DeviceVip(c,"device-psiphon").refresh(null);var license=updated.getJSONObject("license");if("quota_reached".equals(license.optString("status"))){assertTrue(license.getLong("up")+license.getLong("down")<=license.getLong("quota"));quota=true;break;}}catch(Exception ignored){}Thread.sleep(1000);}
   assertTrue("Managed quota must stop traffic",quota);long end=SystemClock.elapsedRealtime()+12000;while(vpn.status==VpnController.Status.CONNECTED&&SystemClock.elapsedRealtime()<end){vpn.refreshRemote();Thread.sleep(250);}assertFalse("UI must stop claiming Connected after quota",vpn.status==VpnController.Status.CONNECTED);report("Managed Psiphon live quota cut verified without allowance overrun");
  }finally{vpn.disconnect();waitState(vpn,VpnController.Status.IDLE,25000);}
 }
 public void testRestoredAllowance()throws Exception{
  var c=getInstrumentation().getTargetContext();var result=new com.kvpn.vip.DeviceVip(c,"device-psiphon").refresh(null);var key=result.getJSONObject("license");assertEquals("psiphon",key.getString("protocol"));assertEquals("active",key.getString("status"));assertTrue("Allowance is unlimited",key.isNull("quota"));assertTrue("Used bytes retained",key.getLong("up")+key.getLong("down")>0);report("Android managed Psiphon: restored unlimited allowance cached; Active; used bytes retained");
 }
 private String get(Network network,String url)throws Exception{var connection=(javax.net.ssl.HttpsURLConnection)network.openConnection(new java.net.URL(url),java.net.Proxy.NO_PROXY);connection.setConnectTimeout(12000);connection.setReadTimeout(12000);try(var in=connection.getInputStream()){return new String(Streams.read(in,65536),java.nio.charset.StandardCharsets.UTF_8);}finally{connection.disconnect();}}
 private void waitState(VpnController vpn,VpnController.Status state,long timeout)throws Exception{long until=SystemClock.elapsedRealtime()+timeout;while(SystemClock.elapsedRealtime()<until){vpn.refreshRemote();if(vpn.status==state)return;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);Thread.sleep(250);}assertEquals(vpn.message,state,vpn.status);}
 private View find(View view,String text){if(text.equals(view.getContentDescription()))return view;if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){View match=find(group.getChildAt(i),text);if(match!=null)return match;}return null;}
 private void report(String text){Bundle b=new Bundle();b.putString("stream",text+"\n");getInstrumentation().sendStatus(0,b);}
}
