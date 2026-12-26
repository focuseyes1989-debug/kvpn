package com.kvpn.app;
import java.io.IOException;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Strict inline certificate profile. No downloaded directives are executed. */
public final class PrivateOpenVpnProfile {
 public final String host,name;public final int port;
 private final Map<String,String> options;
 private PrivateOpenVpnProfile(Map<String,String> values,String host,int port,String name){this.options=values;this.host=host;this.port=port;this.name=name;}
 public static PrivateOpenVpnProfile parse(String text)throws IOException {
  if(text==null||text.length()>65536||text.indexOf('\0')>=0)throw bad();
  Map<String,String> out=new HashMap<>();Matcher blocks=Pattern.compile("<(ca|cert|key|tls-crypt-v2|tls-crypt)>\\s*(.*?)\\s*</\\1>",Pattern.DOTALL).matcher(text.replace("\r",""));StringBuffer rest=new StringBuffer();
  while(blocks.find()){if(out.put(blocks.group(1),blocks.group(2))!=null)throw bad();blocks.appendReplacement(rest,"");}blocks.appendTail(rest);
  Set<String> allowed=new HashSet<>(Arrays.asList("client","dev","proto","remote","remote-cert-tls","verify-x509-name","tls-version-min","data-ciphers","cipher","auth","mssfix","explicit-exit-notify","nobind","persist-key","persist-tun","verb","resolv-retry"));
  for(String raw:rest.toString().split("\n")){String line=raw.trim();if(line.isEmpty()||line.startsWith("#")||line.startsWith(";"))continue;String[] pair=line.split("\\s+",2);if(!allowed.contains(pair[0])||out.put(pair[0],pair.length==2?pair[1]:"")!=null)throw bad();}
  if(!out.keySet().containsAll(Arrays.asList("client","ca","cert","key"))||!"".equals(out.get("client"))||!"tun".equals(out.get("dev"))||!Arrays.asList("udp","udp4").contains(out.get("proto"))||!"server".equals(out.get("remote-cert-tls"))||!Arrays.asList("1.2","1.3").contains(out.get("tls-version-min"))||!"SHA256".equals(out.get("auth")))throw bad();
  String[] remote=out.getOrDefault("remote","").split("\\s+"),verify=out.getOrDefault("verify-x509-name","").split("\\s+");int port;
  try{port=remote.length==2?Integer.parseInt(remote[1]):0;}catch(NumberFormatException e){throw bad();}
  if(remote.length!=2||!GateDirectory.publicIp(remote[0])||port<1||port>65535||verify.length!=2||!"name".equals(verify[1])||!verify[0].matches("[A-Za-z0-9_.-]{1,128}"))throw bad();
  String[] ciphers=out.getOrDefault("data-ciphers","").split(":");if(ciphers.length<1||ciphers.length>2||new HashSet<>(Arrays.asList(ciphers)).size()!=ciphers.length)throw bad();
  for(String cipher:ciphers)if(!Arrays.asList("AES-256-GCM","AES-128-GCM").contains(cipher))throw bad();
  if(!Arrays.asList(ciphers).contains(out.get("cipher")))throw bad();
  for(String tag:new String[]{"ca","cert"})if(!out.get(tag).startsWith("-----BEGIN CERTIFICATE-----")||!out.get(tag).endsWith("-----END CERTIFICATE-----"))throw bad();
  if(!out.get("key").matches("(?s)-----BEGIN (?:RSA |EC )?PRIVATE KEY-----.*-----END (?:RSA |EC )?PRIVATE KEY-----"))throw bad();
  if(out.containsKey("tls-crypt")==out.containsKey("tls-crypt-v2"))throw bad();
  String control=out.get(out.containsKey("tls-crypt-v2")?"tls-crypt-v2":"tls-crypt"),kind=out.containsKey("tls-crypt-v2")?"OpenVPN tls-crypt-v2 client key":"OpenVPN Static key V1";
  if(!control.contains("-----BEGIN "+kind+"-----")||!control.contains("-----END "+kind+"-----"))throw bad();
  if(!out.getOrDefault("mssfix","1360").matches("1[2-4][0-9]{2}"))throw bad();
  for(String flag:new String[]{"nobind","persist-key","persist-tun"})if(out.containsKey(flag)&&!out.get(flag).isEmpty())throw bad();
  if(out.containsKey("explicit-exit-notify")&&!"1".equals(out.get("explicit-exit-notify")))throw bad();
  if(out.containsKey("resolv-retry")&&!"infinite".equals(out.get("resolv-retry")))throw bad();
  if(out.containsKey("verb")&&!out.get("verb").matches("[0-4]"))throw bad();
  return new PrivateOpenVpnProfile(out,remote[0],port,verify[0]);
 }
 private static IOException bad(){return new IOException("Use a compatible private UDP .ovpn profile with inline certificates, tls-crypt and server-name verification.");}
 public JSONObject endpoint()throws JSONException {
  JSONArray ciphers=new JSONArray();for(String cipher:options.get("data-ciphers").split(":"))ciphers.put(cipher);
  JSONObject tls=new JSONObject().put("certificate",new JSONArray().put(options.get("ca"))).put("client_certificate",new JSONArray().put(options.get("cert"))).put("client_key",new JSONArray().put(options.get("key"))).put("remote_certificate_tls","server").put("server_name",name).put("server_name_type","name").put("version_min",options.get("tls-version-min")).put("control_wrap",new JSONObject().put("type",options.containsKey("tls-crypt-v2")?"tls_crypt_v2":"tls_crypt").put("key",new JSONArray().put(options.get(options.containsKey("tls-crypt-v2")?"tls-crypt-v2":"tls-crypt"))));
  return new JSONObject().put("type","openvpn-client").put("tag","free-vpn").put("server",host).put("server_port",port).put("network","udp").put("data_ciphers",ciphers).put("data_ciphers_fallback",options.get("cipher")).put("auth","SHA256").put("allow_compression","no").put("route_no_pull",true).put("system",false).put("block_ipv6",true).put("mss_fix",Integer.parseInt(options.getOrDefault("mssfix","1360"))).put("explicit_exit_notify",1).put("tls",tls);
 }
 public String engineConfig()throws Exception {
  JSONObject dns=new JSONObject().put("type","https").put("tag","secure-dns").put("server","1.1.1.1").put("server_port",443).put("path","/dns-query").put("detour","free-vpn");
  JSONObject tun=new JSONObject().put("type","tun").put("tag","tun").put("address",new JSONArray().put("172.29.91.1/30").put("fdfe:dcba:9911::1/126")).put("mtu",1280).put("auto_route",true).put("strict_route",true).put("stack","gvisor");
  return new JSONObject().put("log",new JSONObject().put("level","warn").put("timestamp",false)).put("inbounds",new JSONArray().put(tun)).put("endpoints",new JSONArray().put(endpoint())).put("dns",new JSONObject().put("servers",new JSONArray().put(dns)).put("final","secure-dns").put("strategy","ipv4_only")).put("route",new JSONObject().put("auto_detect_interface",true).put("final","free-vpn").put("default_domain_resolver","secure-dns").put("rules",new JSONArray().put(new JSONObject().put("action","sniff")).put(new JSONObject().put("protocol","dns").put("action","hijack-dns")))).toString();
 }
}
