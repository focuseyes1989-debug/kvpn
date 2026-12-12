package com.kvpn.app;
import android.content.Context;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
/** Public provider credentials are fetched over HTTPS, validated and cached encrypted, never bundled. */
final class OutlineProvider {
 static final String PAGE="https://www.vpnbook.com/freevpn/outline-vpn",PRIVACY="https://www.vpnbook.com/contact";
 static final class Result {final List<OutlineServer> servers;final String source;Result(List<OutlineServer> servers,String source){this.servers=servers;this.source=source;}}
 private static final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"outline-provider");t.setDaemon(true);return t;});
 static List<OutlineServer> parse(String html)throws IOException{
  if(html.length()>1024*1024)throw new IOException("Provider directory too large.");List<OutlineServer> servers=new ArrayList<>();Set<String> seen=new HashSet<>();Matcher links=Pattern.compile("ss://[^\\s\"'<>\\\\]+").matcher(html);
  while(links.find()){try{OutlineServer server=OutlineServer.parse(links.group().replace("&amp;","&"));if(seen.add(server.host))servers.add(server);}catch(IOException ignored){}}
  if(servers.isEmpty())throw new IOException("No compatible public keys available. Retry later.");return servers;
 }
 private static final okhttp3.OkHttpClient client=new okhttp3.OkHttpClient.Builder().proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false).connectTimeout(7,TimeUnit.SECONDS).readTimeout(20,TimeUnit.SECONDS).callTimeout(40,TimeUnit.SECONDS)
  .dns(hostname->{if(!hostname.equals("www.vpnbook.com"))throw new UnknownHostException("Unexpected provider hostname");List<InetAddress> ipv4=new ArrayList<>();for(InetAddress address:InetAddress.getAllByName(hostname))if(address instanceof Inet4Address&&GateDirectory.publicIp(address.getHostAddress()))ipv4.add(address);if(ipv4.isEmpty())throw new UnknownHostException("No provider IPv4 address");return ipv4;}).build();
 private static List<OutlineServer> fetch()throws Exception{
  okhttp3.Request request=new okhttp3.Request.Builder().url(PAGE).header("User-Agent","K-VPN-Android").build();
  try(okhttp3.Response response=client.newCall(request).execute()){
   if(response.code()!=200||response.body()==null)throw new IOException("Provider HTTP "+response.code());
   try(InputStream in=response.body().byteStream();ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
    byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(bytes.size()+n>1024*1024)throw new IOException("Provider directory too large.");bytes.write(buffer,0,n);String text=bytes.toString("UTF-8");if(text.contains("ss://")){try{List<OutlineServer> found=parse(text);if(found.size()==3)return found;}catch(IOException ignored){}}}
    return parse(bytes.toString("UTF-8"));
   }
  }
 }
 static void refreshWhileConnected(Context context,java.util.function.BooleanSupplier active){
  worker.submit(()->{if(!active.getAsBoolean())return;try{List<OutlineServer> live=fetch();if(!active.getAsBoolean())return;JSONArray keys=new JSONArray();for(OutlineServer server:live)keys.put(server.encoded());new ProfileStore(context,"outline_public").save(new JSONObject().put("time",System.currentTimeMillis()).put("keys",keys).toString());}catch(Exception ignored){}});
 }
 static void importKey(Context context,String key)throws Exception{
  OutlineServer imported=OutlineServer.parse(key.trim());ProfileStore cache=new ProfileStore(context,"outline_public");Map<String,OutlineServer> servers=new LinkedHashMap<>();
  try{JSONObject previous=new JSONObject(cache.load());JSONArray keys=previous.getJSONArray("keys");if(keys.length()<=3)for(int n=0;n<keys.length();n++){OutlineServer server=OutlineServer.parse(keys.getString(n));servers.put(server.host,server);}}catch(Exception ignored){}
  servers.put(imported.host,imported);JSONArray keys=new JSONArray();for(OutlineServer server:servers.values())keys.put(server.encoded());cache.save(new JSONObject().put("time",System.currentTimeMillis()).put("keys",keys).toString());
 }
 static Result load(Context context)throws IOException{return load(context,false);}
 static Result load(Context context,boolean refresh)throws IOException{
  ProfileStore cache=new ProfileStore(context,"outline_public");
  if(!refresh)try{JSONObject saved=new JSONObject(cache.load());long age=System.currentTimeMillis()-saved.getLong("time");if(age>=0&&age<15*60*1000L){List<OutlineServer> servers=new ArrayList<>();JSONArray keys=saved.getJSONArray("keys");if(keys.length()>3)throw new IOException();for(int i=0;i<keys.length();i++)servers.add(OutlineServer.parse(keys.getString(i)));if(!servers.isEmpty())return new Result(servers,"Saved keys · VPNBook");}}catch(Exception ignored){}
  Future<List<OutlineServer>> request=worker.submit(OutlineProvider::fetch);
  try{List<OutlineServer> live=request.get(45,TimeUnit.SECONDS);JSONObject saved=new JSONObject().put("time",System.currentTimeMillis());JSONArray keys=new JSONArray();for(OutlineServer s:live)keys.put(s.encoded());saved.put("keys",keys);try{cache.save(saved.toString());}catch(Exception ignored){}return new Result(live,"Live keys · VPNBook");}
  catch(Exception error){request.cancel(true);if(error instanceof InterruptedException){Thread.currentThread().interrupt();throw new IOException("Provider request canceled.");}
   try{JSONObject saved=new JSONObject(cache.load());long age=System.currentTimeMillis()-saved.getLong("time");if(age<0||age>24*60*60*1000L)throw new IOException();JSONArray keys=saved.getJSONArray("keys");if(keys.length()>3)throw new IOException();List<OutlineServer> servers=new ArrayList<>();for(int i=0;i<keys.length();i++)servers.add(OutlineServer.parse(keys.getString(i)));if(servers.isEmpty())throw new IOException();return new Result(servers,"Saved keys · VPNBook");}catch(Exception ignored){Throwable cause=error instanceof ExecutionException&&error.getCause()!=null?error.getCause():error;throw new IOException("Could not load free Shadowsocks servers ("+cause.getClass().getSimpleName()+"). Retry or use WARP/VPN Gate.",cause);}
  }
 }
}
