package com.kvpn.app;
import android.app.Dialog;
import android.content.*;
import android.net.*;
import android.os.*;
import android.test.InstrumentationTestCase;
import android.view.*;

/** Requires the user to open the app and accept the real Auto notice themselves. */
@SuppressWarnings("deprecation") public class AutoModeDeviceTest extends InstrumentationTestCase {
 public void testControlledWarpFailureFallsBackToReality()throws Exception {
  Context c=getInstrumentation().getTargetContext();var prefs=c.getSharedPreferences("settings",0);
  assertTrue("Existing user Auto consent required",prefs.getBoolean("auto_terms_accepted",false));
  assertNull(VpnService.prepare(c));
  var monitor=getInstrumentation().addMonitor(MainActivity.class.getName(),null,false);
  getInstrumentation().runOnMainSync(()->c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK)));
  report("Waiting for foreground for controlled WARP failure test");
  MainActivity activity=(MainActivity)monitor.waitForActivityWithTimeout(120000);getInstrumentation().removeMonitor(monitor);assertNotNull(activity);
  VpnController vpn=((KApplication)c.getApplicationContext()).controller();
  assertTrue("Only test an existing personal profile",vpn.store.usingDefault()&&vpn.store.hasPersonalDefault());
  String original=vpn.store.load();boolean automatic=prefs.getBoolean("auto_endpoint",true);
  try {
   vpn.disconnect();waitState(vpn,VpnController.Status.IDLE,20000);
   // TEST-NET endpoint is deliberately unreachable; identity/keys remain unchanged.
   vpn.store.savePersonalDefault(ConfigTools.withEndpoint(original,"192.0.2.1:500"));
   prefs.edit().putBoolean("auto_endpoint",false).commit();
   getInstrumentation().runOnMainSync(()->{try{
    var menu=MainActivity.class.getDeclaredMethod("networkMenu");menu.setAccessible(true);menu.invoke(activity);
    var field=MainActivity.class.getDeclaredField("networkPicker");field.setAccessible(true);Dialog dialog=(Dialog)field.get(activity);
    find(dialog.getWindow().getDecorView(),"Use Auto WARP then REALITY").performClick();
    var toggle=MainActivity.class.getDeclaredMethod("toggle");toggle.setAccessible(true);toggle.invoke(activity);
   }catch(Exception error){throw new RuntimeException(error);}});
   waitState(vpn,VpnController.Status.CONNECTED,240000);
   assertTrue("Auto selection must remain",vpn.autoMode());assertTrue("REALITY must be the actual fallback",vpn.autoUsingReality);
   assertTrue("Verified REALITY required",vpn.verification.contains("REALITY"));
   report("Controlled unreachable WARP → actual verified REALITY fallback passed");
  } finally {
   vpn.disconnect();try{waitState(vpn,VpnController.Status.IDLE,30000);}finally{
    vpn.store.savePersonalDefault(original);prefs.edit().putBoolean("auto_endpoint",automatic).commit();
    assertEquals("Exact original profile restored",original,vpn.store.load());
   }
  }
 }
 public void testAutoWithRealUserConsent()throws Exception {
  Context c=getInstrumentation().getTargetContext();assertNull("Existing VPN permission required",VpnService.prepare(c));
  var monitor=getInstrumentation().addMonitor(MainActivity.class.getName(),null,false);
  getInstrumentation().runOnMainSync(()->c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK)));
  report("Waiting for K VPN foreground");MainActivity activity=(MainActivity)monitor.waitForActivityWithTimeout(120000);getInstrumentation().removeMonitor(monitor);assertNotNull(activity);
  VpnController vpn=((KApplication)c.getApplicationContext()).controller();
  try {
   vpn.disconnect();waitState(vpn,VpnController.Status.IDLE,20000);
   getInstrumentation().runOnMainSync(()->{try{
    var menu=MainActivity.class.getDeclaredMethod("networkMenu");menu.setAccessible(true);menu.invoke(activity);
    var field=MainActivity.class.getDeclaredField("networkPicker");field.setAccessible(true);Dialog dialog=(Dialog)field.get(activity);
    View choice=find(dialog.getWindow().getDecorView(),"Use Auto WARP then REALITY");assertNotNull(choice);choice.performClick();
    var toggle=MainActivity.class.getDeclaredMethod("toggle");toggle.setAccessible(true);toggle.invoke(activity);
   }catch(Exception error){throw new RuntimeException(error);}});
   report("Auto selected; waiting for user consent (no consent is granted by this test)");
   long until=SystemClock.elapsedRealtime()+120000;while(!c.getSharedPreferences("settings",0).getBoolean("auto_terms_accepted",false)&&SystemClock.elapsedRealtime()<until)Thread.sleep(250);
   assertTrue("User must accept Auto notice",c.getSharedPreferences("settings",0).getBoolean("auto_terms_accepted",false));
   waitState(vpn,VpnController.Status.CONNECTED,240000);assertTrue(vpn.autoMode());
   Network owned=null;ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
   for(Network network:cm.getAllNetworks()){LinkProperties p=cm.getLinkProperties(network);if(p!=null)for(LinkAddress address:p.getLinkAddresses())if(address.getAddress().getHostAddress().equals("172.29.91.1"))owned=network;}
   assertNotNull("Owned VPN interface required",owned);
   var connection=(javax.net.ssl.HttpsURLConnection)owned.openConnection(new java.net.URL("https://1.1.1.1/cdn-cgi/trace"),java.net.Proxy.NO_PROXY);connection.setConnectTimeout(12000);connection.setReadTimeout(12000);String trace;
   try(var in=connection.getInputStream()){trace=new String(Streams.read(in,8192),java.nio.charset.StandardCharsets.UTF_8);}finally{connection.disconnect();}
   if(!vpn.autoUsingReality)assertTrue("Actual WARP exit must verify",trace.contains("warp=on")||trace.contains("warp=plus"));
   report("Auto connected and HTTPS verified through "+(vpn.autoUsingReality?"REALITY":"WARP"));
  }finally {vpn.disconnect();waitState(vpn,VpnController.Status.IDLE,25000);assertFalse(vpn.autoUsingReality);}
 }
 private void waitState(VpnController vpn,VpnController.Status state,long timeout)throws Exception {long until=SystemClock.elapsedRealtime()+timeout;while(SystemClock.elapsedRealtime()<until){vpn.refreshRemote();if(vpn.status==state)return;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);Thread.sleep(250);}assertEquals(vpn.message,state,vpn.status);}
 private View find(View view,String label){if(label.equals(view.getContentDescription()))return view;if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){View result=find(group.getChildAt(i),label);if(result!=null)return result;}return null;}
 private void report(String text){Bundle b=new Bundle();b.putString("stream",text+"\n");getInstrumentation().sendStatus(0,b);}
}
