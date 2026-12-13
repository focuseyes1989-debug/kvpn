package com.kvpn.app;
import android.content.*;import android.net.*;import android.os.*;import android.test.InstrumentationTestCase;import org.json.*;
/** Run with -PkvpnNativeTest. No keep-awake lock, polling or traffic during the idle window. */
@SuppressWarnings("deprecation") public class BatteryConnectionDeviceTest extends InstrumentationTestCase {
 public void testScreenOffConnections()throws Exception{
  Context c=getInstrumentation().getTargetContext();assertTrue(android.app.Application.getProcessName().endsWith(":free"));assertNull("Existing VPN permission required",VpnService.prepare(c));
  assertTrue("Existing user WARP consent required",c.getSharedPreferences("settings",0).getBoolean("warp_terms_accepted",false));
  VpnController v=((KApplication)c.getApplicationContext()).controller();JSONArray results=new JSONArray();
  try{for(boolean dns:new boolean[]{false,true}){
   v.disconnect();Thread.sleep(2500);
   Intent start=new Intent(c,FreeVpnService.class).setAction(NativeVpnIpc.CONNECT).putExtra("session","battery-check-"+dns).putExtra("warp",!dns).putExtra("warp_consent",true).putExtra("dns_only",dns).putExtra("country","JP").putExtra("auto_endpoint",true).putExtra("imported",!new ProfileRepository(c).usingDefault());c.startForegroundService(start);
   long until=SystemClock.elapsedRealtime()+180000;while(v.status!=VpnController.Status.CONNECTED&&SystemClock.elapsedRealtime()<until){if(v.status==VpnController.Status.ERROR)fail(v.message);Thread.sleep(500);}assertEquals(v.message,VpnController.Status.CONNECTED,v.status);
   var field=VpnController.class.getDeclaredField("freeService");field.setAccessible(true);FreeVpnService service=(FreeVpnService)field.get(v);assertNotNull(service);NativeVpnIpc.observe(c,false);
   Bundle progress=new Bundle();progress.putString("stream","READY_SCREEN_OFF "+(dns?"DNS":"WARP")+"\n");getInstrumentation().sendStatus(0,progress);
   PowerManager power=c.getSystemService(PowerManager.class);until=SystemClock.elapsedRealtime()+20000;while(power.isInteractive()&&SystemClock.elapsedRealtime()<until)Thread.sleep(250);assertFalse("Screen must be off for the idle test",power.isInteractive());Thread.sleep(2500);
   long connected=v.connectedAt,run=count(service,"monitorRuns"),samples=count(service,"trafficSamples"),notices=count(service,"notificationUpdates"),cpu=android.os.Process.getElapsedCpuTime();Network network=owned(c);assertNotNull(network);
   Thread.sleep(65000);
   assertEquals("Connection must remain active",VpnController.Status.CONNECTED,v.status);assertEquals("No reconnect during screen-off idle",connected,v.connectedAt);assertEquals(network,owned(c));
   long runs=count(service,"monitorRuns")-run,reads=count(service,"trafficSamples")-samples,writes=count(service,"notificationUpdates")-notices,cpuMs=android.os.Process.getElapsedCpuTime()-cpu;
   assertTrue("No 1.5-second background loop",runs<=4);assertEquals("No background traffic-counter sampling",0L,reads);assertEquals("No unchanged notification writes",0L,writes);
   var lock=FreeVpnService.class.getDeclaredField("connectingWake");lock.setAccessible(true);assertFalse("Connected must release its setup wake lock",((PowerManager.WakeLock)lock.get(service)).isHeld());
   if(dns)assertTrue(DnsOnlyProbe.verify(network));else{String trace=get(network);assertTrue("Screen-off WARP must still carry HTTPS",trace.contains("warp=on")||trace.contains("warp=plus"));}
   JSONObject result=new JSONObject().put("mode",dns?"DNS-only":"WARP").put("idle_seconds",65).put("monitor_runs",runs).put("counter_samples",reads).put("notification_updates",writes).put("process_cpu_ms",cpuMs).put("same_connection",true);results.put(result);progress=new Bundle();progress.putString("stream",result.toString()+"\n");getInstrumentation().sendStatus(0,progress);
  }}finally{v.disconnect();Thread.sleep(2500);try(var output=new java.io.FileOutputStream(new java.io.File(c.getExternalFilesDir(null),"battery-idle-results.json"))){output.write(results.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));}}
 }
 private long count(Object service,String name)throws Exception{var field=FreeVpnService.class.getDeclaredField(name);field.setAccessible(true);return field.getLong(service);}
 private Network owned(Context c){ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);Network latest=null;for(Network n:cm.getAllNetworks()){LinkProperties links=cm.getLinkProperties(n);if(links!=null)for(LinkAddress address:links.getLinkAddresses())if(address.getAddress().getHostAddress().equals("172.29.91.1")&&(latest==null||n.getNetworkHandle()>latest.getNetworkHandle()))latest=n;}return latest;}
 private String get(Network n)throws Exception{var connection=(javax.net.ssl.HttpsURLConnection)n.openConnection(new java.net.URL("https://1.1.1.1/cdn-cgi/trace"),java.net.Proxy.NO_PROXY);connection.setConnectTimeout(12000);connection.setReadTimeout(12000);connection.setUseCaches(false);try(var input=connection.getInputStream()){return new String(Streams.read(input,8192),java.nio.charset.StandardCharsets.UTF_8);}finally{connection.disconnect();}}
}
