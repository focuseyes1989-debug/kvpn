package com.kvpn.app;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.util.*;
import org.json.*;

/** Deliberately supports only VLESS REALITY over TCP, with optional Vision. */
final class VlessProfile {
 final String key,host,uuid,sni,publicKey,shortId,fingerprint,flow;
 final int port;
 private VlessProfile(String key,String host,int port,String uuid,Map<String,String> q){this.key=key;this.host=host;this.port=port;this.uuid=uuid;sni=q.get("sni");publicKey=q.get("pbk");shortId=q.getOrDefault("sid","");fingerprint=q.getOrDefault("fp","chrome");flow=q.getOrDefault("flow","");}
 static VlessProfile parse(String key)throws IOException{
  try{
   if(key==null||key.length()>8192||!key.equals(key.trim())||key.chars().anyMatch(c->c<32))throw new Exception();
   URI u=new URI(key);String host=u.getHost(),uuid=u.getRawUserInfo();
   if(!"vless".equals(u.getScheme())||host==null||!validHost(host)||u.getPort()<1||u.getPort()>65535||uuid==null||!uuid.matches("[a-fA-F0-9]{8}(-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}")||!(u.getPath().isEmpty()||u.getPath().equals("/")))throw new Exception();
   Map<String,String> q=new HashMap<>();if(u.getRawQuery()==null)throw new Exception();
   Set<String> allowed=new HashSet<>(Arrays.asList("security","type","encryption","flow","sni","pbk","sid","fp","spx"));
   for(String part:u.getRawQuery().split("&",-1)){String[] pair=part.split("=",2);if(pair.length!=2)throw new Exception();String name=decode(pair[0]),value=decode(pair[1]);if(!allowed.contains(name)||q.put(name,value)!=null||value.chars().anyMatch(c->c<32))throw new Exception();}
   if(!"reality".equals(q.get("security"))||!"tcp".equals(q.getOrDefault("type","tcp"))||!"none".equals(q.getOrDefault("encryption","none"))||!Arrays.asList("","xtls-rprx-vision").contains(q.getOrDefault("flow",""))||!validHost(q.getOrDefault("sni",""))||q.get("sni").matches("[0-9.]+"))throw new Exception();
   String pbk=q.getOrDefault("pbk","");if(!pbk.matches("[A-Za-z0-9_-]{43}")||Base64.getUrlDecoder().decode(pbk).length!=32||!q.getOrDefault("sid","").matches("(?:[a-fA-F0-9]{2}){0,8}")||!Arrays.asList("chrome","firefox","safari","edge").contains(q.getOrDefault("fp","chrome")))throw new Exception();
   if(host.matches("[0-9.]+")&&!GateDirectory.publicIp(host))throw new Exception();
   return new VlessProfile(key,host,u.getPort(),uuid,q);
  }catch(Exception e){throw new IOException("Use a valid vless:// REALITY TCP key (UUID, SNI, public key and supported fingerprint). WebSocket, gRPC and XHTTP are not supported.");}
 }
 private static String decode(String value)throws java.io.UnsupportedEncodingException{return URLDecoder.decode(value,"UTF-8");}
 private static boolean validHost(String value){return value.length()<=253&&value.matches("(?i)[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?")&&!value.contains("..")&&value.contains(".");}
 String label(){return "VLESS + REALITY";}
 String engineConfig(String ip)throws Exception{
  if(!GateDirectory.publicIp(ip))throw new IOException("Server address unavailable.");
  JSONObject tls=new JSONObject().put("enabled",true).put("server_name",sni).put("utls",new JSONObject().put("enabled",true).put("fingerprint",fingerprint)).put("reality",new JSONObject().put("enabled",true).put("public_key",publicKey).put("short_id",shortId));
  JSONObject outbound=new JSONObject().put("type","vless").put("tag","free-vpn").put("server",ip).put("server_port",port).put("uuid",uuid).put("tls",tls).put("packet_encoding","xudp");if(!flow.isEmpty())outbound.put("flow",flow);
  return OutlineServer.tunnelConfig(outbound);
 }
}
