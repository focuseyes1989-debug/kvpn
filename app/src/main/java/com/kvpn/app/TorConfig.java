package com.kvpn.app;

import org.json.*;

/** TCP and DNS go through Tor. Other UDP is rejected, never sent directly. */
final class TorConfig {
 static JSONObject tunnel(int port)throws Exception {
  if(port<1||port>65535)throw new IllegalArgumentException("Invalid local Tor port");
  JSONObject outbound=new JSONObject().put("type","socks").put("tag","free-vpn").put("server","127.0.0.1").put("server_port",port).put("version","5").put("network","tcp");
  JSONObject config=new JSONObject(OutlineServer.tunnelConfig(outbound));
  config.getJSONObject("route").getJSONArray("rules").put(new JSONObject().put("network","udp").put("action","reject"));
  return config;
 }
 static JSONObject viaWarp(int torPort,int relayPort,String password,String warp)throws Exception{
  if(relayPort<1||relayPort>65535||password==null||password.length()<16)throw new IllegalArgumentException("Invalid Tor relay listener");
  JSONObject config=tunnel(torPort);
  config.getJSONArray("inbounds").put(new JSONObject().put("type","mixed").put("tag","tor-relay").put("listen","127.0.0.1").put("listen_port",relayPort).put("users",new JSONArray().put(new JSONObject().put("username","kvpn").put("password",password))));
  NativeWarpTransport.attachTor(config,warp);return config;
 }
 private TorConfig(){}
}
