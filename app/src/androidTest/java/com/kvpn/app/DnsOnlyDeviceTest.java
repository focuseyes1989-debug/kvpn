package com.kvpn.app;
import android.content.*;import android.net.*;import android.os.*;import android.test.InstrumentationTestCase;
/** Checks existing user-approved VPN permission, split routes and encrypted resolution. */
@SuppressWarnings("deprecation") public class DnsOnlyDeviceTest extends InstrumentationTestCase {
 public void testDnsAndCleanup()throws Exception {
  Context c=getInstrumentation().getTargetContext();getInstrumentation().waitForIdleSync();assertNull("Existing Android VPN permission required",VpnService.prepare(c));
  VpnController vpn=((KApplication)c.getApplicationContext()).controller();vpn.disconnect();Thread.sleep(2500);var p=c.getSharedPreferences("settings",0);
  java.util.Map<String,?> saved=new java.util.HashMap<>(p.getAll());
  try {
   p.edit().putBoolean("free_vpn",true).putBoolean("dns_only",true).putBoolean("tor_mode",false).putBoolean("vless_mode",false).putBoolean("outline_mode",false).commit();
   getInstrumentation().runOnMainSync(()->{c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));vpn.connectRemoteFree();});long until=SystemClock.elapsedRealtime()+30000;
   while(SystemClock.elapsedRealtime()<until){vpn.refreshRemote();if(vpn.status==VpnController.Status.CONNECTED)break;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);Thread.sleep(500);}
   assertEquals(vpn.message,VpnController.Status.CONNECTED,vpn.status);assertEquals("Encrypted DNS verified",vpn.verification);assertEquals("",vpn.exitIp);
   ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);Network owned=null;
   for(Network n:cm.getAllNetworks()){LinkProperties links=cm.getLinkProperties(n);if(links==null)continue;boolean ours=false;for(LinkAddress a:links.getLinkAddresses())if(a.getAddress().getHostAddress().equals("172.29.91.1"))ours=true;if(!ours)continue;owned=n;for(RouteInfo r:links.getRoutes())assertFalse("DNS only must have no default route",r.isDefaultRoute());assertEquals(2,links.getDnsServers().size());}
   assertNotNull(owned);assertTrue(DnsOnlyProbe.verify(owned));assertTrue("System resolver must work",owned.getAllByName("one.one.one.one").length>0);
   try(java.net.Socket socket=new java.net.Socket()){socket.connect(new java.net.InetSocketAddress("1.1.1.1",443),8000);assertFalse("Ordinary traffic must not originate from TUN",socket.getLocalAddress().getHostAddress().equals("172.29.91.1"));}
   vpn.disconnect();until=SystemClock.elapsedRealtime()+15000;while(vpn.status!=VpnController.Status.IDLE&&SystemClock.elapsedRealtime()<until){vpn.refreshRemote();Thread.sleep(250);}assertEquals(VpnController.Status.IDLE,vpn.status);Thread.sleep(1500);
   for(Network n:cm.getAllNetworks()){LinkProperties links=cm.getLinkProperties(n);if(links!=null)for(LinkAddress a:links.getLinkAddresses())assertFalse("TUN must be removed",a.getAddress().getHostAddress().equals("172.29.91.1"));}
  }finally{vpn.disconnect();Thread.sleep(1500);var e=p.edit();for(String key:new String[]{"free_vpn","dns_only","tor_mode","vless_mode","outline_mode"}){Object value=saved.get(key);if(value instanceof Boolean)e.putBoolean(key,(Boolean)value);else e.remove(key);}e.commit();}
 }
}
