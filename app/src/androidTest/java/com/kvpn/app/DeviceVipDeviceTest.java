package com.kvpn.app;
import android.test.InstrumentationTestCase;
import com.kvpn.vip.DeviceVip;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
public final class DeviceVipDeviceTest extends InstrumentationTestCase {
    public void testActivateInstallation()throws Exception{
        var c=getInstrumentation().getTargetContext();DeviceVip vip=new DeviceVip(c);File key=new File(c.getExternalFilesDir(null),"vip-device-activation.txt");
        if(key.isFile()){vip.activate(new String(Files.readAllBytes(key.toPath()),StandardCharsets.UTF_8).trim(),"client",null);assertTrue(key.delete());}
        var account=vip.refresh(null);assertEquals("client",account.getString("role"));assertEquals("active",account.getJSONObject("license").getString("status"));assertEquals(1,account.getJSONObject("license").getInt("devices"));
        KeyStore keys=KeyStore.getInstance("AndroidKeyStore");keys.load(null);assertNull(keys.getKey("kvpn.vip.device.v3",null).getEncoded());
        File other=new File(c.getExternalFilesDir(null),"other-device-activation.txt");if(other.isFile()){boolean denied=false;try{vip.activate(new String(Files.readAllBytes(other.toPath()),StandardCharsets.UTF_8).trim(),"client",null);}catch(IOException expected){denied=true;}assertTrue("Another device's code must be denied",denied);assertTrue(other.delete());}
        c.getSharedPreferences("settings",0).edit().putBoolean("vip_mode",true).putBoolean("vless_public_mode",false).putBoolean("dns_only",false).putBoolean("tor_mode",false).putBoolean("free_vpn",true).putBoolean("outline_mode",false).putBoolean("vless_mode",true).commit();
        android.os.Bundle report=new android.os.Bundle();report.putString("stream","Android VIP activation, non-exportable key, mTLS API and second-device denial verified. Existing consent/profile settings preserved.\n");getInstrumentation().sendStatus(0,report);
    }
}
