package com.kvpn.app;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Fetches data only from a fixed public feed; never executes subscription configuration. */
final class VlessDirectory {
 static final String SOURCE="https://github.com/Au1rxx/free-vpn-subscriptions";
 private static final String BASE="https://raw.githubusercontent.com/Au1rxx/free-vpn-subscriptions/main/output/";
 static final class Countries {final List<String> codes;final boolean cached;Countries(List<String> codes,boolean cached){this.codes=codes;this.cached=cached;}}
 static final class Keys {final List<VlessProfile> profiles;final boolean cached;Keys(List<VlessProfile> profiles,boolean cached){this.profiles=profiles;this.cached=cached;}}
 private static final ExecutorService worker=Executors.newFixedThreadPool(2,r->{Thread t=new Thread(r,"vless-directory");t.setDaemon(true);return t;});
 private static final okhttp3.OkHttpClient client=new okhttp3.OkHttpClient.Builder().proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false).connectTimeout(6,TimeUnit.SECONDS).readTimeout(12,TimeUnit.SECONDS).callTimeout(20,TimeUnit.SECONDS).dns(host->{if(!host.equals("raw.githubusercontent.com"))throw new UnknownHostException();List<InetAddress> out=new ArrayList<>();for(InetAddress a:InetAddress.getAllByName(host))if(a instanceof Inet4Address&&GateDirectory.publicIp(a.getHostAddress()))out.add(a);if(out.isEmpty())throw new UnknownHostException();return out;}).build();
 static boolean country(String code){return code!=null&&Arrays.asList(Locale.getISOCountries()).contains(code);}
 static List<String> parseCountries(String text)throws Exception{
  if(text.length()>256*1024)throw new IOException();JSONObject countries=new JSONObject(text).getJSONObject("by_country");List<String> out=new ArrayList<>();for(Iterator<String> i=countries.keys();i.hasNext();){String code=i.next();if(country(code)&&countries.optInt(code,0)>0)out.add(code);}out.sort(Comparator.comparing(c->new Locale("",c).getDisplayCountry(Locale.ENGLISH)));if(out.isEmpty())throw new IOException();return out;
 }
 static List<VlessProfile> parseKeys(String text)throws IOException{
  if(text.length()>4*1024*1024)throw new IOException("Directory too large.");String decoded=text.trim();try{if(!decoded.contains("://"))decoded=new String(Base64.getMimeDecoder().decode(decoded),StandardCharsets.UTF_8);}catch(IllegalArgumentException e){throw new IOException("Invalid public feed.");}
  List<VlessProfile> out=new ArrayList<>();Set<String> seen=new HashSet<>();int bytes=0;for(String line:decoded.split("\n")){try{VlessProfile p=VlessProfile.parse(line.trim().split("#",2)[0]);if(seen.add(p.host+":"+p.port+":"+p.uuid)){if(bytes+p.key.getBytes(StandardCharsets.UTF_8).length>100000)break;out.add(p);bytes+=p.key.getBytes(StandardCharsets.UTF_8).length;}}catch(IOException ignored){}if(out.size()>=20)break;}if(out.isEmpty())throw new IOException("No compatible REALITY TCP servers in this country.");return out;
 }
 private static String fetch(String path,int limit)throws Exception{
  okhttp3.Call call=client.newCall(new okhttp3.Request.Builder().url(BASE+path).header("User-Agent","K-VPN-Android").build());Future<String> pending=worker.submit(()->{try(okhttp3.Response response=call.execute()){if(response.code()!=200||response.body()==null)throw new IOException();try(InputStream in=response.body().byteStream()){byte[] data=Streams.read(in,limit+1);if(data.length>limit)throw new IOException();return new String(data,StandardCharsets.UTF_8);}}});
  try{return pending.get(23,TimeUnit.SECONDS);}catch(Exception e){call.cancel();pending.cancel(true);if(e instanceof InterruptedException){Thread.currentThread().interrupt();throw new IOException("Canceled.");}throw new IOException("Public directory unavailable.");}
 }
 private static JSONObject saved(Context context,String slot,long age)throws Exception{JSONObject saved=new JSONObject(new ProfileStore(context,slot).load());long elapsed=System.currentTimeMillis()-saved.getLong("time");if(elapsed<0||elapsed>age)throw new IOException();return saved;}
 private static void save(Context context,String slot,String data){try{new ProfileStore(context,slot).save(new JSONObject().put("time",System.currentTimeMillis()).put("data",data).toString());}catch(Exception ignored){}}
 static Countries countries(Context context,boolean refresh)throws IOException{
  if(!refresh)try{return new Countries(parseCountries(saved(context,"vless_countries",15*60*1000).getString("data")),true);}catch(Exception ignored){}
  try{String data=fetch("status.json",256*1024);List<String> codes=parseCountries(data);save(context,"vless_countries",data);return new Countries(codes,false);}catch(Exception e){if(Thread.currentThread().isInterrupted())throw new IOException("Canceled.");try{return new Countries(parseCountries(saved(context,"vless_countries",24*60*60*1000L).getString("data")),true);}catch(Exception ignored){throw new IOException("Countries unavailable. Connect WARP to refresh, or import a key.");}}
 }
 static Keys keys(Context context,String code,boolean refresh)throws IOException{
  if(!country(code))throw new IOException("Choose a valid country.");String slot="vless_public_"+code.toLowerCase(Locale.ROOT);
  if(!refresh)try{return new Keys(parseKeys(saved(context,slot,15*60*1000).getString("data")),true);}catch(Exception ignored){}
  try{List<VlessProfile> profiles=parseKeys(fetch("by-country/v2ray-base64-"+code+".txt",4*1024*1024));StringBuilder data=new StringBuilder();for(VlessProfile p:profiles)data.append(p.key).append('\n');save(context,slot,data.toString());return new Keys(profiles,false);}catch(Exception e){if(Thread.currentThread().isInterrupted())throw new IOException("Canceled.");try{return new Keys(parseKeys(saved(context,slot,24*60*60*1000L).getString("data")),true);}catch(Exception ignored){throw new IOException("No compatible public keys available for this country. Choose another country or refresh via WARP.");}}
 }
}
