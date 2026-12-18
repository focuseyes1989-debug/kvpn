package com.kvpn.app;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
/** Strict SIP002 subset for the explicitly selected public provider; no plugins or scripts. */
final class OutlineServer {
 final String host,country,method,password;final int port;
 private OutlineServer(String host,String country,int port,String method,String password){this.host=host;this.country=country;this.port=port;this.method=method;this.password=password;}
 static String country(String host){switch(host){case "pl134.vpnbook.com":case "pl140.vpnbook.com":return "PL";case "ca225.vpnbook.com":return "CA";default:return "";}}
 static OutlineServer parse(String key)throws IOException{return parse(key,false);}
 static OutlineServer parsePrivate(String key)throws IOException{return parse(key,true);}
 private static OutlineServer parse(String key,boolean personal)throws IOException{
  try{if(key==null||key.length()>2048)throw new Exception();URI uri=new URI(key);String host=uri.getHost();if(!"ss".equals(uri.getScheme())||host==null||(!personal&&country(host).isEmpty())||uri.getPort()<1||uri.getPort()>65535||!(uri.getPath().isEmpty()||uri.getPath().equals("/"))||uri.getRawQuery()!=null&&!uri.getRawQuery().equals("outline=1"))throw new Exception();
   if(personal&&(!host.matches("[A-Za-z0-9.-]+")||!host.contains(".")||host.matches("[0-9.]+")&&!GateDirectory.publicIp(host)))throw new Exception();
   String user=uri.getRawUserInfo();if(user==null||user.length()>1024)throw new Exception();String auth=new String(Base64.getUrlDecoder().decode(user),StandardCharsets.UTF_8);int colon=auth.indexOf(':');if(colon<1)throw new Exception();String method=auth.substring(0,colon),password=auth.substring(colon+1);
   if(!Arrays.asList("chacha20-ietf-poly1305","aes-128-gcm","aes-256-gcm").contains(method)||password.isEmpty()||password.length()>256||password.indexOf('\n')>=0||password.indexOf('\r')>=0)throw new Exception();return new OutlineServer(host,country(host),uri.getPort(),method,password);
  }catch(Exception error){throw new IOException("Unsupported Shadowsocks key. Use an ss:// key with a public server address and supported AEAD cipher.");}
 }
 String label(){if(country.isEmpty())return "VIP · Outline";return new Locale("",country).getDisplayCountry(Locale.ENGLISH)+" · "+host.split("\\.")[0];}
 String encoded(){return "ss://"+Base64.getUrlEncoder().withoutPadding().encodeToString((method+":"+password).getBytes(StandardCharsets.UTF_8))+"@"+host+":"+port;}
 String engineConfig(String ip)throws Exception{
  if(!GateDirectory.publicIp(ip))throw new IOException("Provider address unavailable.");
  JSONObject outbound=new JSONObject().put("type","shadowsocks").put("tag","free-vpn").put("server",ip).put("server_port",port).put("method",method).put("password",password);
  return tunnelConfig(outbound);
 }
 static String tunnelConfig(JSONObject outbound)throws Exception{
  JSONObject dns=new JSONObject().put("type","https").put("tag","secure-dns").put("server","1.1.1.1").put("server_port",443).put("path","/dns-query").put("detour","free-vpn");
  JSONObject tun=new JSONObject().put("type","tun").put("tag","tun").put("address",new JSONArray().put("172.29.91.1/30").put("fdfe:dcba:9911::1/126")).put("mtu",1280).put("auto_route",true).put("strict_route",true).put("stack","gvisor");
  return new JSONObject().put("log",new JSONObject().put("level","warn")).put("inbounds",new JSONArray().put(tun)).put("outbounds",new JSONArray().put(outbound)).put("dns",new JSONObject().put("servers",new JSONArray().put(dns)).put("final","secure-dns").put("strategy","ipv4_only")).put("route",new JSONObject().put("auto_detect_interface",true).put("final","free-vpn").put("default_domain_resolver","secure-dns").put("rules",new JSONArray().put(new JSONObject().put("action","sniff")).put(new JSONObject().put("protocol","dns").put("action","hijack-dns")))).toString();
 }
}
