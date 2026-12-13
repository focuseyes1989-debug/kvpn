package com.kvpn.app;
import org.json.*;
/** Only synthetic resolver addresses enter the TUN; ordinary traffic bypasses it. */
final class DnsOnlyConfig {
 static JSONObject build() throws Exception {
  JSONObject direct=new JSONObject().put("type","direct").put("tag","dns-direct");
  JSONObject dns=new JSONObject().put("type","https").put("tag","secure-dns").put("server","1.1.1.1").put("server_port",443).put("path","/dns-query");
  JSONObject tun=new JSONObject().put("type","tun").put("tag","dns-tun").put("address",new JSONArray().put("172.29.91.1/32").put("fdfe:dcba:9911::1/128")).put("auto_route",false).put("strict_route",false).put("stack","gvisor").put("mtu",1280);
  return new JSONObject().put("log",new JSONObject().put("level","warn")).put("inbounds",new JSONArray().put(tun)).put("outbounds",new JSONArray().put(direct)).put("dns",new JSONObject().put("servers",new JSONArray().put(dns)).put("final","secure-dns")).put("route",new JSONObject().put("auto_detect_interface",true).put("rules",new JSONArray().put(new JSONObject().put("port",53).put("action","hijack-dns")).put(new JSONObject().put("action","reject"))));
 }
 private DnsOnlyConfig(){}
}
