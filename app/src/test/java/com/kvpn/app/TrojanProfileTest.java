package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.IOException;
import org.json.JSONObject;
public final class TrojanProfileTest {
 private final String key="trojan://secret%2Bvalue@8.8.8.8:443?security=tls&type=tcp&sni=server.example#Family";
 @Test public void parsesEncodedPasswordAndEnforcesCertificateName()throws Exception{var p=TrojanProfile.parse(key);assertEquals("secret+value",p.password);assertEquals("server.example",p.sni);var c=new JSONObject(p.engineConfig("8.8.8.8"));var outbound=c.getJSONArray("outbounds").getJSONObject(0);assertEquals("trojan",outbound.getString("type"));assertFalse(outbound.getJSONObject("tls").optBoolean("insecure"));assertEquals("free-vpn",c.getJSONObject("dns").getJSONArray("servers").getJSONObject(0).getString("detour"));}
 @Test public void rejectsInsecureTlsUnsupportedTransportAndPrivateHosts()throws Exception{for(String bad:new String[]{key+"&allowInsecure=1",key.replace("type=tcp","type=ws"),key.replace("security=tls","security=none"),key.replace("8.8.8.8","127.0.0.1"),key.replace("sni=server.example","sni=127.0.0.1"),key.replace("secret%2Bvalue","bad%0Asecret"),key.replace("&type=tcp","&type=tcp&type=tcp")})try{TrojanProfile.parse(bad.replace("#Family&","&"));fail("Unsafe key accepted");}catch(IOException expected){}}
}
