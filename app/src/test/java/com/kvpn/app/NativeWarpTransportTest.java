package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.nio.file.*;
import org.json.*;
public class NativeWarpTransportTest {
 private String profile()throws Exception{return new String(Files.readAllBytes(Paths.get("src/main/assets/warp-bootstrap-0.conf")),java.nio.charset.StandardCharsets.UTF_8);}
 @Test public void chainsCommunityVpnWithoutChangingFinalRoute()throws Exception{
  JSONObject root=new JSONObject().put("endpoints",new JSONArray().put(new JSONObject().put("tag","free-vpn"))).put("route",new JSONObject().put("final","free-vpn"));
  String profile=ConfigTools.withEndpoint(profile(),"188.114.98.1:500").replaceAll("(?m)^Reserved\\s*=.*$","Reserved = 255,128,1");
  NativeWarpTransport.attach(root,profile);assertEquals("free-vpn",root.getJSONObject("route").getString("final"));assertEquals("warp-transport",root.getJSONArray("endpoints").getJSONObject(0).getString("detour"));JSONObject warp=root.getJSONArray("endpoints").getJSONObject(1);assertEquals("wireguard",warp.getString("type"));assertFalse(warp.getBoolean("system"));JSONArray reserved=warp.getJSONArray("peers").getJSONObject(0).getJSONArray("reserved");assertEquals(255,reserved.getInt(0));assertEquals(128,reserved.getInt(1));assertEquals(1,reserved.getInt(2));
 }
 @Test public void refusesBootstrapDnsLoops()throws Exception{
  try{NativeWarpTransport.attach(new JSONObject().put("endpoints",new JSONArray().put(new JSONObject())),ConfigTools.withEndpoint(profile(),"example.invalid:500"));fail();}catch(java.io.IOException expected){}
 }
 @Test public void chainsShadowsocksButKeepsProviderAsFinalExit()throws Exception{
  JSONObject root=new JSONObject().put("outbounds",new JSONArray().put(new JSONObject().put("type","shadowsocks").put("tag","free-vpn"))).put("route",new JSONObject().put("final","free-vpn")).put("dns",new JSONObject().put("servers",new JSONArray().put(new JSONObject().put("detour","free-vpn"))));
  NativeWarpTransport.attach(root,ConfigTools.withEndpoint(profile(),"188.114.98.1:500"));assertEquals("warp-transport",root.getJSONArray("outbounds").getJSONObject(0).getString("detour"));assertEquals("free-vpn",root.getJSONObject("route").getString("final"));assertEquals("free-vpn",root.getJSONObject("dns").getJSONArray("servers").getJSONObject(0).getString("detour"));assertEquals("wireguard",root.getJSONArray("endpoints").getJSONObject(0).getString("type"));
 }
}
