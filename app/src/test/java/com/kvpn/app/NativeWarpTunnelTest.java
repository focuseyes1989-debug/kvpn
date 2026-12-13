package com.kvpn.app;
import org.junit.Test;import static org.junit.Assert.*;import org.json.*;
public class NativeWarpTunnelTest {
 @Test public void warpEndpointCarriesInternetAndEncryptedDns()throws Exception{
  String profile=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("src/main/assets/warp-bootstrap-0.conf")),java.nio.charset.StandardCharsets.UTF_8);JSONObject root=NativeWarpTransport.tunnel(ConfigTools.withEndpoint(profile,"188.114.98.1:500"));
  assertEquals("wireguard",root.getJSONArray("endpoints").getJSONObject(0).getString("type"));assertEquals("warp-transport",root.getJSONObject("route").getString("final"));assertEquals("warp-transport",root.getJSONObject("dns").getJSONArray("servers").getJSONObject(0).getString("detour"));
  assertEquals("188.114.98.1",root.getJSONArray("endpoints").getJSONObject(0).getJSONArray("peers").getJSONObject(0).getString("address"));assertFalse(root.toString().contains("127.0.0.1"));assertEquals("Keep WARP NAT mapping alive",25,root.getJSONArray("endpoints").getJSONObject(0).getJSONArray("peers").getJSONObject(0).getInt("persistent_keepalive_interval"));
  JSONArray rules=root.getJSONObject("route").getJSONArray("rules");assertEquals("hijack-dns",rules.getJSONObject(1).getString("action"));assertTrue(root.getJSONArray("inbounds").getJSONObject(0).getBoolean("auto_route"));
 }
}
