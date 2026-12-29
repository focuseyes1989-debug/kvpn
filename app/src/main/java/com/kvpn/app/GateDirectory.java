package com.kvpn.app;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Bounded public directory; downloaded directives are never executed. */
public final class GateDirectory {
 public static List<Server> candidates(List<Server> all,String country,int limit){List<Server> sorted=new ArrayList<>();for(Server s:all)if(s.country.equals(country))sorted.add(s);sorted.sort((a,b)->Long.compare(b.score,a.score));List<Server> picked=new ArrayList<>();Set<String> ranges=new HashSet<>();for(Server s:sorted){String subnet=s.ip.substring(0,s.ip.lastIndexOf('.'));if(ranges.add(subnet))picked.add(s);if(picked.size()>=limit)return picked;}for(Server s:sorted){if(!picked.contains(s))picked.add(s);if(picked.size()>=limit)break;}return picked;}

 public static final class Server {
  public final String ip,country,config;public final long score;
  Server(String ip,String country,long score,String config){this.ip=ip;this.country=country;this.score=score;this.config=config;}
  public String name(){return new Locale("",country).getDisplayCountry(Locale.ENGLISH);}
  private volatile GateTransport transport;
  GateTransport transport(){
   if(transport==null)try{options();}catch(IOException invalid){throw new IllegalArgumentException("Invalid VPN Gate profile",invalid);}
   return transport;
  }
  Map<String,String> options()throws IOException{
   if(config.length()>65536)throw new IOException("Oversized community profile");
   Map<String,String> out=new HashMap<>();Matcher blocks=Pattern.compile("<(ca|cert|key)>\\s*(.*?)\\s*</\\1>",Pattern.DOTALL).matcher(config);StringBuffer rest=new StringBuffer();
   while(blocks.find()){if(out.put(blocks.group(1),blocks.group(2))!=null)throw new IOException("Duplicate certificate");blocks.appendReplacement(rest,"");}blocks.appendTail(rest);
   Set<String> allowed=new HashSet<>(Arrays.asList("dev","proto","remote","cipher","data-ciphers","auth","resolv-retry","nobind","persist-key","persist-tun","client","verb"));
   for(String raw:rest.toString().split("\\n")){String line=raw.trim();if(line.isEmpty()||line.startsWith("#")||line.startsWith(";"))continue;String[] p=line.split("\\s+",2);if(!allowed.contains(p[0])||out.put(p[0],p.length==2?p[1]:"")!=null)throw new IOException("Unsupported community profile");}
   String[] remote=out.getOrDefault("remote","").split("\\s+");int port=0;try{if(remote.length==2)port=Integer.parseInt(remote[1]);}catch(NumberFormatException ignored){}
   if(remote.length!=2||!remote[0].equals(ip)||!publicIp(ip)||port<1||port>65535||!"tun".equals(out.get("dev"))||!out.keySet().containsAll(Arrays.asList("ca","cert","key"))||!Arrays.asList("tcp","udp").contains(out.get("proto"))||!Arrays.asList("AES-128-CBC","AES-192-CBC","AES-256-CBC").contains(out.get("cipher"))||!Arrays.asList("SHA1","SHA256","SHA384","SHA512").contains(out.get("auth")))throw new IOException("Unsupported community settings");transport="udp".equals(out.get("proto"))?GateTransport.UDP:GateTransport.TCP;return out;
  }
  public String engineConfig()throws Exception{
   Map<String,String> p=options();String cipher=p.get("cipher");
   JSONObject endpoint=new JSONObject().put("type","openvpn-client").put("tag","free-vpn").put("server",ip).put("server_port",Integer.parseInt(p.get("remote").split("\\s+")[1])).put("network",p.get("proto")).put("data_ciphers",new JSONArray().put(cipher)).put("data_ciphers_fallback",cipher).put("auth",p.get("auth")).put("block_ipv6",true).put("tls",new JSONObject().put("certificate",p.get("ca")).put("client_certificate",p.get("cert")).put("client_key",p.get("key")).put("remote_certificate_tls","server"));
   JSONObject dns=new JSONObject().put("type","https").put("tag","secure-dns").put("server","1.1.1.1").put("server_port",443).put("path","/dns-query").put("detour","free-vpn");
   JSONObject tun=new JSONObject().put("type","tun").put("tag","tun").put("address",new JSONArray().put("172.29.91.1/30").put("fdfe:dcba:9911::1/126")).put("mtu",1280).put("auto_route",true).put("strict_route",true).put("stack","gvisor");
   return new JSONObject().put("log",new JSONObject().put("level",BuildConfig.NATIVE_DIAGNOSTICS?"debug":"warn").put("timestamp",false)).put("inbounds",new JSONArray().put(tun)).put("endpoints",new JSONArray().put(endpoint)).put("dns",new JSONObject().put("servers",new JSONArray().put(dns)).put("final","secure-dns").put("strategy","ipv4_only")).put("route",new JSONObject().put("auto_detect_interface",true).put("final","free-vpn").put("default_domain_resolver","secure-dns").put("rules",new JSONArray().put(new JSONObject().put("action","sniff")).put(new JSONObject().put("protocol","dns").put("action","hijack-dns")))).toString();
  }
 }
 public static boolean publicIp(String ip){if(!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;String[] parts=ip.split("\\.");int[] b=new int[4];for(int i=0;i<4;i++){b[i]=Integer.parseInt(parts[i]);if(b[i]>255)return false;}return b[0]!=0&&b[0]!=10&&b[0]!=127&&b[0]<224&&!(b[0]==169&&b[1]==254)&&!(b[0]==172&&b[1]>=16&&b[1]<=31)&&!(b[0]==192&&b[1]==168)&&!(b[0]==100&&b[1]>=64&&b[1]<=127);}
 public static List<Server> fetch()throws IOException{
  HttpsURLConnection c=(HttpsURLConnection)new URL("https://www.vpngate.net/api/iphone/").openConnection(Proxy.NO_PROXY);c.setConnectTimeout(7000);c.setReadTimeout(7000);try(InputStream in=c.getInputStream()){return parse(new String(Streams.read(in,8*1024*1024+1),StandardCharsets.UTF_8));}finally{c.disconnect();}
 }
 public static List<Server> parse(String csv)throws IOException{
  if(csv.length()>8*1024*1024)throw new IOException("Oversized server directory");List<Server> out=new ArrayList<>();Set<String> seen=new HashSet<>();Set<String> countries=new HashSet<>(Arrays.asList(Locale.getISOCountries()));
  for(String line:csv.split("\\n")){if(line.startsWith("*")||line.startsWith("#")||line.trim().isEmpty())continue;List<String> r=csvRow(line.trim());if(r.size()!=15||!countries.contains(r.get(6))||!publicIp(r.get(1))||r.get(14).length()>90000)continue;try{Server s=new Server(r.get(1),r.get(6),Long.parseLong(r.get(2)),new String(Base64.getDecoder().decode(r.get(14)),StandardCharsets.UTF_8));s.options();if(seen.add(s.ip+":"+s.transport()))out.add(s);}catch(IOException|IllegalArgumentException ignored){}if(out.size()>=2000)break;}return out;
 }
 static List<String> csvRow(String line){List<String> out=new ArrayList<>();StringBuilder b=new StringBuilder();boolean quote=false;for(int i=0;i<line.length();i++){char c=line.charAt(i);if(c=='"'){if(quote&&i+1<line.length()&&line.charAt(i+1)=='"'){b.append('"');i++;}else quote=!quote;}else if(c==','&&!quote){out.add(b.toString());b.setLength(0);}else b.append(c);}if(quote)return Collections.emptyList();out.add(b.toString());return out;}
}
