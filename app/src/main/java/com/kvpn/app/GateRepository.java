package com.kvpn.app;
import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** An explicitly dated public snapshot keeps blocked directory APIs from hiding all countries. */
final class GateRepository {
 static final class Result {final List<GateDirectory.Server> servers;final String source;Result(List<GateDirectory.Server> servers,String source){this.servers=servers;this.source=source;}}
 private static final java.util.concurrent.ExecutorService network=java.util.concurrent.Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"vpn-directory");t.setDaemon(true);return t;});
 private static volatile long failedAt;
 private static volatile Result recent;
 static synchronized Result load(Context context)throws IOException {return load(context,false);}
 static synchronized Result load(Context context,boolean refresh)throws IOException {
  if(refresh||System.currentTimeMillis()-failedAt>=5*60*1000L){try{java.util.concurrent.Future<List<GateDirectory.Server>> request=network.submit(GateDirectory::fetch);List<GateDirectory.Server> live;try{live=request.get(10,java.util.concurrent.TimeUnit.SECONDS);}catch(Exception error){request.cancel(true);if(error instanceof InterruptedException)Thread.currentThread().interrupt();throw new IOException("Live directory unavailable.",error);}if(live.isEmpty())throw new IOException("Empty directory");Result result=new Result(live,"Live directory");save(context,live);recent=result;return result;}catch(IOException error){failedAt=System.currentTimeMillis();}}
  return forConnection(context);
 }
 static Result forConnection(Context context)throws IOException {
  if(recent!=null)return new Result(recent.servers,"Cached directory (this session)");
  try(InputStream in=context.getAssets().open("vpngate-directory.csv");InputStream time=context.getAssets().open("vpngate-directory-time.txt")){
   String date=new String(Streams.read(time,128),StandardCharsets.UTF_8).trim();long age=System.currentTimeMillis()-java.time.Instant.parse(date).toEpochMilli();if(age< -86400000)throw new IOException("Invalid cached directory date.");
  File disk=new File(context.getCacheDir(),"public-vpn-directory.json");if(disk.isFile()&&disk.lastModified()>=java.time.Instant.parse(date).toEpochMilli()){try(InputStream cache=new FileInputStream(disk)){return decode(new String(Streams.read(cache,8*1024*1024+1),StandardCharsets.UTF_8));}catch(Exception ignored){}}
   List<GateDirectory.Server> servers=GateDirectory.parse(new String(Streams.read(in,8*1024*1024+1),StandardCharsets.UTF_8));if(servers.isEmpty())throw new IOException("No compatible cached servers");return new Result(servers,"Cached directory · "+date.substring(0,10));
  }catch(java.time.format.DateTimeParseException error){throw new IOException("Invalid cached directory date.");}
 }
 static Result decode(String text)throws IOException {
  if(text.length()>8*1024*1024)throw new IOException("Oversized directory cache");
  try{org.json.JSONObject root=new org.json.JSONObject(text);String date=root.getString("at");java.time.Instant.parse(date);org.json.JSONArray rows=root.getJSONArray("servers");if(rows.length()>2000)throw new IOException("Too many cached servers");List<GateDirectory.Server> result=new ArrayList<>();java.util.Set<String> countries=new java.util.HashSet<>(java.util.Arrays.asList(java.util.Locale.getISOCountries()));for(int i=0;i<rows.length();i++){org.json.JSONObject row=rows.getJSONObject(i);String country=row.getString("country");if(!countries.contains(country))throw new IOException("Invalid cached country");GateDirectory.Server server=new GateDirectory.Server(row.getString("ip"),country,row.getLong("score"),row.getString("config"));server.options();result.add(server);}if(result.isEmpty())throw new IOException("Empty directory cache");return new Result(result,"Cached directory · "+date.substring(0,10));}catch(org.json.JSONException|java.time.format.DateTimeParseException error){throw new IOException("Invalid directory cache",error);}
 }
 static String encode(List<GateDirectory.Server> servers)throws IOException {
  try{org.json.JSONArray rows=new org.json.JSONArray();for(GateDirectory.Server server:servers)rows.put(new org.json.JSONObject().put("ip",server.ip).put("country",server.country).put("score",server.score).put("config",server.config));return new org.json.JSONObject().put("at",java.time.Instant.now().toString()).put("servers",rows).toString();}catch(org.json.JSONException error){throw new IOException("Could not cache directory",error);}
 }
 private static void save(Context context,List<GateDirectory.Server> servers){File temp=null;try{byte[] bytes=encode(servers).getBytes(StandardCharsets.UTF_8);if(bytes.length>8*1024*1024)return;temp=File.createTempFile("vpn-directory-",".tmp",context.getCacheDir());try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);out.getFD().sync();}if(!temp.renameTo(new File(context.getCacheDir(),"public-vpn-directory.json")))temp.delete();}catch(IOException ignored){if(temp!=null)temp.delete();}}

}
