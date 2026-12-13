package com.kvpn.app;
import com.wireguard.config.Config;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
/** A verified personal WARP profile can carry community VPN transports when their direct route is blocked. */
final class NativeWarpTransport {
 static JSONObject tunnel(String profile)throws Exception{
  String ep=ConfigTools.endpoint(profile);int colon=ep.lastIndexOf(':');String host=ep.substring(0,colon).replace("[","").replace("]","");
  if(!host.matches("[0-9a-fA-F:.]+")){String ip="";for(java.net.InetAddress address:java.net.InetAddress.getAllByName(host))if(address instanceof java.net.Inet4Address){ip=address.getHostAddress();break;}if(ip.isEmpty())throw new IOException("WARP endpoint could not be resolved.");profile=ConfigTools.withEndpoint(profile,ip+ep.substring(colon));}
  JSONObject root=new JSONObject(OutlineServer.tunnelConfig(new JSONObject().put("type","direct").put("tag","unused")));
  root.put("endpoints",new JSONArray().put(endpoint(profile)));root.getJSONObject("route").put("final","warp-transport");root.getJSONObject("dns").getJSONArray("servers").getJSONObject(0).put("detour","warp-transport");return root;
 }
 static void attach(JSONObject root,String text)throws Exception{
  JSONObject warp=endpoint(text);
  JSONArray endpoints=root.optJSONArray("endpoints");if(endpoints==null){endpoints=new JSONArray();root.put("endpoints",endpoints);}
  JSONObject target=null;JSONArray outbounds=root.optJSONArray("outbounds");if(outbounds!=null)for(int i=0;i<outbounds.length();i++){JSONObject outbound=outbounds.getJSONObject(i);if("free-vpn".equals(outbound.optString("tag"))&&"shadowsocks".equals(outbound.optString("type")))target=outbound;}
  if(target==null&&endpoints.length()>0)target=endpoints.getJSONObject(0);if(target==null)throw new IOException("No community transport to chain.");
  target.put("detour","warp-transport");endpoints.put(warp);
 }
 static void attachTor(JSONObject root,String text)throws Exception{
  root.put("endpoints",new JSONArray().put(endpoint(text)));
  JSONArray rules=new JSONArray().put(new JSONObject().put("inbound",new JSONArray().put("tor-relay")).put("outbound","warp-transport"));
  JSONArray existing=root.getJSONObject("route").getJSONArray("rules");for(int i=0;i<existing.length();i++)rules.put(existing.get(i));root.getJSONObject("route").put("rules",rules);
 }
 private static JSONObject endpoint(String text)throws Exception{
  Config config=Config.parse(new ByteArrayInputStream(ConfigTools.wireguardConfig(text).getBytes(StandardCharsets.UTF_8)));
  if(config.getPeers().size()!=1)throw new IOException("One WARP transport peer is required.");
  String ep=ConfigTools.endpoint(text);int colon=ep.lastIndexOf(':');String host=ep.substring(0,colon).replace("[","").replace("]","");int port=Integer.parseInt(ep.substring(colon+1));
  if(!host.matches("[0-9a-fA-F:.]+"))throw new IOException("Connect WARP once to save a working IP route.");
  JSONArray addresses=new JSONArray();for(var address:config.getInterface().getAddresses())addresses.put(address.toString());
  byte[] reserved=ConfigTools.reserved(text);JSONArray bytes=new JSONArray();for(byte value:reserved==null?new byte[]{0,0,0}:reserved)bytes.put(value&255);
  JSONObject peer=new JSONObject().put("address",host).put("port",port).put("public_key",config.getPeers().get(0).getPublicKey().toBase64()).put("allowed_ips",new JSONArray().put("0.0.0.0/0").put("::/0")).put("persistent_keepalive_interval",25).put("reserved",bytes);
  JSONObject warp=new JSONObject().put("type","wireguard").put("tag","warp-transport").put("system",false).put("mtu",1280).put("address",addresses).put("private_key",config.getInterface().getKeyPair().getPrivateKey().toBase64()).put("peers",new JSONArray().put(peer));
  return warp;

 }
}
