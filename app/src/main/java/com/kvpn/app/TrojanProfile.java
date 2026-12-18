package com.kvpn.app;
import java.net.URI;
import java.net.URLDecoder;
import java.io.IOException;
import java.util.*;
import org.json.JSONObject;
final class TrojanProfile {
 final String host,password,sni;final int port;
 private TrojanProfile(String h,int p,String secret,String name){host=h;port=p;password=secret;sni=name;}
 static TrojanProfile parse(String key)throws IOException{
  try{
   if(key==null||key.length()>8192||!key.equals(key.trim())||key.chars().anyMatch(c->c<32||c==127))throw new Exception();
   URI u=new URI(key);String host=u.getHost();if(!"trojan".equals(u.getScheme())||!host(host)||u.getPort()<1||u.getPort()>65535||!(u.getPath().isEmpty()||u.getPath().equals("/")))throw new Exception();
   if(host.matches("[0-9.]+")&&!GateDirectory.publicIp(host))throw new Exception();
   String password=decode(u.getRawUserInfo());if(password.isEmpty()||password.length()>512||password.chars().anyMatch(c->c<32||c==127))throw new Exception();
   Map<String,String> q=new HashMap<>();if(u.getRawQuery()!=null)for(String part:u.getRawQuery().split("&",-1)){String[] pair=part.split("=",2);if(pair.length!=2)throw new Exception();String name=decode(pair[0]),value=decode(pair[1]);if(!Arrays.asList("sni","security","type").contains(name)||q.put(name,value)!=null)throw new Exception();}
   String sni=q.getOrDefault("sni",host);if(!host(sni)||(sni.matches("[0-9.]+")&&!GateDirectory.publicIp(sni))||!q.getOrDefault("security","tls").equals("tls")||!q.getOrDefault("type","tcp").equals("tcp"))throw new Exception();
   return new TrojanProfile(host,u.getPort(),password,sni);
  }catch(Exception e){throw new IOException("Use a trojan:// TLS TCP key with a valid certificate hostname/SNI. Insecure TLS, WebSocket and gRPC are not supported.");}
 }
 private static boolean host(String s){return s!=null&&s.length()<=253&&s.matches("(?i)[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?")&&s.contains(".")&&!s.contains("..");}
 private static String decode(String s)throws Exception{return URLDecoder.decode(s.replace("+","%2B"),"UTF-8");}
 String engineConfig(String ip)throws Exception{if(!GateDirectory.publicIp(ip))throw new IOException("Public server address required.");return OutlineServer.tunnelConfig(new JSONObject().put("type","trojan").put("tag","free-vpn").put("server",ip).put("server_port",port).put("password",password).put("tls",new JSONObject().put("enabled",true).put("server_name",sni)));}
}
