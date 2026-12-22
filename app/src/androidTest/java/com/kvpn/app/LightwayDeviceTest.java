package com.kvpn.app;
import android.test.InstrumentationTestCase;
import android.content.*;
import android.net.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import com.kvpn.vip.DeviceVip;
public final class LightwayDeviceTest extends InstrumentationTestCase {
    public void testLibrary(){String hash=lightway.LightwayBridgeKt.getLightwayClientHash();assertNotNull(hash);assertTrue(hash.length()>=7);android.os.Bundle report=new android.os.Bundle();report.putString("stream","Official Lightway mobile library loaded: "+hash+"\n");getInstrumentation().sendStatus(0,report);}
    public void testActivateAndSelect()throws Exception{
        Context c=getInstrumentation().getTargetContext();DeviceVip identity=new DeviceVip(c,"device-lightway");File input=new File(c.getExternalFilesDir(null),"lightway-activation.txt");
        if(input.isFile()){identity.activate(new String(Files.readAllBytes(input.toPath()),StandardCharsets.UTF_8).trim(),"client",null);assertTrue(input.delete());}
        var cfg=identity.refresh(null);assertEquals("lightway",cfg.getJSONObject("license").getString("protocol"));assertEquals("active",cfg.getJSONObject("license").getString("status"));
        KeyStore keys=KeyStore.getInstance("AndroidKeyStore");keys.load(null);assertNull(keys.getKey("kvpn.vip.device.v3",null).getEncoded());
        File other=new File(c.getExternalFilesDir(null),"lightway-other-device.txt");if(other.isFile()){boolean denied=false;try{identity.activate(new String(Files.readAllBytes(other.toPath()),StandardCharsets.UTF_8).trim(),"client",null);}catch(DeviceVip.ApiException expected){denied=expected.status==403;}assertTrue("Windows-bound key must be denied",denied);assertTrue(other.delete());}
        c.getSharedPreferences("settings",0).edit().putBoolean("free_vpn",true).putBoolean("vip_mode",true).putBoolean("lightway_mode",true).putBoolean("vless_mode",true).putBoolean("vless_public_mode",false).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("outline_mode",false).putBoolean("vless_terms_accepted",false).commit();
    }
    public void testVerifyConnectionAndDisconnect()throws Exception{
        Context c=getInstrumentation().getTargetContext();MainActivity activity=launchActivity(c.getPackageName(),MainActivity.class,null);var vpn=((KApplication)activity.getApplication()).controller();assertNotNull(vpn);assertTrue(vpn.lightwayMode());assertTrue("Accept Lightway notice first",c.getSharedPreferences("settings",0).getBoolean("vless_terms_accepted",false));assertNull("Approve Android VPN request first",VpnService.prepare(c));
        try{getInstrumentation().runOnMainSync(()->{c.startActivity(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));vpn.connectRemoteFree();});long until=android.os.SystemClock.elapsedRealtime()+70000;while(android.os.SystemClock.elapsedRealtime()<until){vpn.refreshRemote();if(vpn.status==VpnController.Status.CONNECTED)break;if(vpn.status==VpnController.Status.ERROR)fail(vpn.message);Thread.sleep(500);}assertEquals(vpn.message,VpnController.Status.CONNECTED,vpn.status);
            ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);Network owned=null;for(Network n:cm.getAllNetworks()){LinkProperties links=cm.getLinkProperties(n);if(links!=null)for(LinkAddress a:links.getLinkAddresses())if("172.29.91.1".equals(a.getAddress().getHostAddress()))owned=n;}assertNotNull(owned);
            var connection=(javax.net.ssl.HttpsURLConnection)owned.openConnection(new java.net.URL("https://speed.cloudflare.com/__down?bytes=200000"),java.net.Proxy.NO_PROXY);connection.setConnectTimeout(15000);connection.setReadTimeout(15000);int bytes=0;try(InputStream in=connection.getInputStream()){byte[] buffer=new byte[32768];int n;while((n=in.read(buffer))>0)bytes+=n;}finally{connection.disconnect();}assertEquals(200000,bytes);
            Thread.sleep(1000);vpn.refreshRemote();Thread.sleep(500);assertTrue(vpn.rx>0);assertTrue(vpn.tx>0);assertEquals("active",new DeviceVip(c,"device-lightway").refresh(null).getJSONObject("license").getString("status"));
        }finally{vpn.disconnect();long until=android.os.SystemClock.elapsedRealtime()+15000;while(vpn.status!=VpnController.Status.IDLE&&android.os.SystemClock.elapsedRealtime()<until){vpn.refreshRemote();Thread.sleep(250);}assertEquals("Lightway must stop cleanly",VpnController.Status.IDLE,vpn.status);}
    }
}
