package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import org.json.*;
public final class OutlineServerTest {
 private String key(String host){return "ss://"+Base64.getUrlEncoder().withoutPadding().encodeToString("chacha20-ietf-poly1305:dummy-test-password".getBytes(StandardCharsets.UTF_8))+"@"+host+":443";}
 @Test public void parsesOnlySelectedProviderAndRoundTrips()throws Exception{var s=OutlineServer.parse(key("pl134.vpnbook.com"));assertEquals("PL",s.country);assertEquals(443,s.port);assertEquals("Poland · pl134",s.label());assertEquals(s.password,OutlineServer.parse(s.encoded()).password);}
 @Test public void rejectsUntrustedHostsPluginsAndBadPorts()throws Exception{for(String bad:new String[]{key("127.0.0.1"),key("other.example"),key("pl134.vpnbook.com")+"?plugin=exec",key("pl134.vpnbook.com").replace(":443",":0"),key("pl134.vpnbook.com").replace("ss://","http://")})try{OutlineServer.parse(bad);fail("Rejected key expected");}catch(IOException expected){}}
 @Test public void providerHtmlIsBoundedAndDeduplicated()throws Exception{String html="<button data-key=\""+key("pl134.vpnbook.com")+"\">x</button> <div>"+key("ca225.vpnbook.com")+"</div> <p>"+key("pl134.vpnbook.com")+"</p>";assertEquals(2,OutlineProvider.parse(html).size());try{OutlineProvider.parse("x".repeat(1024*1024+1));fail();}catch(IOException expected){}}
 @Test public void generatedTunnelHasNoDirectFallbackAndDnsUsesProxy()throws Exception{var server=OutlineServer.parse(key("pl134.vpnbook.com"));JSONObject json=new JSONObject(server.engineConfig("8.8.8.8"));assertEquals("free-vpn",json.getJSONObject("route").getString("final"));assertEquals("shadowsocks",json.getJSONArray("outbounds").getJSONObject(0).getString("type"));assertEquals("free-vpn",json.getJSONObject("dns").getJSONArray("servers").getJSONObject(0).getString("detour"));assertFalse(json.toString().contains("plugin"));assertFalse(json.toString().contains("output"));try{server.engineConfig("192.168.1.1");fail();}catch(IOException expected){}}
 @Test public void privateKeysAcceptPublicHostsWithoutRelaxingProviderParser()throws Exception{var parsed=OutlineServer.parsePrivate(key("8.8.8.8")+"?outline=1#Family");assertEquals("VIP · Outline",parsed.label());assertEquals(443,parsed.port);try{OutlineServer.parse(key("8.8.8.8"));fail();}catch(IOException expected){}}
 @Test public void privateKeysRejectLocalEndpointsAndExecutableOptions()throws Exception{for(String bad:new String[]{key("127.0.0.1"),key("192.168.1.1"),key("localhost"),key("8.8.8.8")+"?plugin=exec",key("8.8.8.8").replace(":443",":0")})try{OutlineServer.parsePrivate(bad);fail();}catch(IOException expected){}}
}
