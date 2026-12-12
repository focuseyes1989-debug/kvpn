package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.*;

public class TorConfigTest {
 @Test public void tcpAndDnsUseTorWithNoDirectFallback()throws Exception{
  JSONObject c=TorConfig.tunnel(19050),out=c.getJSONArray("outbounds").getJSONObject(0);
  assertEquals(1,c.getJSONArray("outbounds").length());assertEquals("socks",out.getString("type"));assertEquals("tcp",out.getString("network"));assertEquals("127.0.0.1",out.getString("server"));
  assertEquals("free-vpn",c.getJSONObject("route").getString("final"));assertEquals("free-vpn",c.getJSONObject("dns").getJSONArray("servers").getJSONObject(0).getString("detour"));
  JSONArray rules=c.getJSONObject("route").getJSONArray("rules");int dns=-1,udp=-1;
  for(int i=0;i<rules.length();i++){JSONObject r=rules.getJSONObject(i);if(r.optString("action").equals("hijack-dns"))dns=i;if(r.optString("network").equals("udp")&&r.optString("action").equals("reject"))udp=i;}
  assertTrue(dns>=0&&udp>dns);
 }
 @Test(expected=IllegalArgumentException.class) public void rejectsInvalidPort()throws Exception{TorConfig.tunnel(0);}
 @Test public void warpCarriesOnlyRelayConnectionsWhileFinalExitStaysTor()throws Exception{
  String profile=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("src/main/assets/warp-bootstrap-0.conf")),java.nio.charset.StandardCharsets.UTF_8);
  JSONObject c=TorConfig.viaWarp(19050,19051,"test-local-random-password",ConfigTools.withEndpoint(profile,"188.114.98.1:500"));
  JSONObject tor=c.getJSONArray("outbounds").getJSONObject(0);assertEquals("socks",tor.getString("type"));assertFalse(tor.has("detour"));assertEquals("free-vpn",c.getJSONObject("route").getString("final"));
  JSONObject rule=c.getJSONObject("route").getJSONArray("rules").getJSONObject(0);assertEquals("tor-relay",rule.getJSONArray("inbound").getString(0));assertEquals("warp-transport",rule.getString("outbound"));
  JSONObject local=c.getJSONArray("inbounds").getJSONObject(1);assertEquals("127.0.0.1",local.getString("listen"));assertEquals("test-local-random-password",local.getJSONArray("users").getJSONObject(0).getString("password"));assertEquals("wireguard",c.getJSONArray("endpoints").getJSONObject(0).getString("type"));
 }
}
