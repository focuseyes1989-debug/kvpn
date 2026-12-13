package com.kvpn.app;

import java.io.*;
import java.net.*;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** User-started, bounded, single-connection estimate. Never creates background jobs. */
final class InternetSpeedTest implements AutoCloseable {
 static final int DOWNLOAD_BYTES=8*1024*1024,UPLOAD_BYTES=512*1024;
 static final String HOST="https://speed.cloudflare.com";
 interface Opener {HttpURLConnection open(URL url)throws IOException;}
 interface Listener {void update(String phase,int percent,Result result,long bytes);}
 static final class Result {
  final double latencyMs,downloadMbps,uploadMbps,liveDownloadMbps;
  Result(double latency,double download,double upload){this(latency,download,upload,Double.NaN);}
  Result(double latency,double download,double upload,double live){latencyMs=latency;downloadMbps=download;uploadMbps=upload;liveDownloadMbps=live;}
 }
 private final Opener opener;private final BooleanSupplier routeValid;private final long budgetMs;
 private final AtomicBoolean canceled=new AtomicBoolean();private volatile boolean expired;
 private volatile HttpURLConnection active;private long used,lastUpdate;private double liveDownload=Double.NaN;private Result result=new Result(Double.NaN,Double.NaN,Double.NaN);
 Result result(){return result;}
 InternetSpeedTest(Opener opener,BooleanSupplier valid){this(opener,valid,60000);}
 InternetSpeedTest(Opener opener,BooleanSupplier valid,long budget){this.opener=opener;routeValid=valid;budgetMs=budget;}
 static double mbps(long bytes,long nanoseconds){if(bytes<=0||nanoseconds<=0)return Double.NaN;return bytes*8000d/nanoseconds;}
 private void check()throws IOException{
  if(expired)throw new IOException("Speed test timed out. Try again on a stable connection.");
  if(canceled.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Test canceled");
  if(!routeValid.getAsBoolean())throw new IOException("Connection changed. Start a new test.");
 }
 private HttpURLConnection open(String path)throws IOException{
  check();HttpURLConnection c=opener.open(new URL(HOST+path));active=c;
  try{check();c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("Cache-Control","no-cache");c.setRequestProperty("User-Agent","KVPN-SpeedTest");return c;}catch(IOException e){c.disconnect();throw e;}
 }
 private void success(HttpURLConnection c)throws IOException{int code=c.getResponseCode();if(code!=200)throw new IOException("Speed test server returned HTTP "+code+". Try again later.");String encoding=c.getContentEncoding();if(encoding!=null&&!encoding.equalsIgnoreCase("identity"))throw new IOException("Server compressed the test data. No valid speed result.");}
 private void progress(Listener listener,String phase,int percent,boolean force){long now=System.nanoTime();if(force||now-lastUpdate>=200000000L){lastUpdate=now;listener.update(phase,percent,new Result(result.latencyMs,result.downloadMbps,result.uploadMbps,liveDownload),used);}}
 Result run(Listener listener)throws IOException{
  ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"kvpn-speed-deadline");t.setDaemon(true);return t;});
  timer.schedule(()->{expired=true;close();},budgetMs,TimeUnit.MILLISECONDS);
  String stage="Latency";try{
   double[] latency=new double[3];
   for(int i=0;i<3;i++){progress(listener,"Measuring HTTPS latency…",i*5,true);HttpURLConnection c=open("/__down?bytes=0&kvpn="+System.nanoTime());try{long start=System.nanoTime();success(c);try(InputStream in=c.getInputStream()){while(in.read()!=-1){check();if(++used>4096)throw new IOException("Unexpected latency response.");}}latency[i]=(System.nanoTime()-start)/1000000d;}finally{c.disconnect();active=null;}check();}
   Arrays.sort(latency);result=new Result(latency[1],Double.NaN,Double.NaN);progress(listener,"Testing download…",15,true);
   stage="Download";HttpURLConnection down=open("/__down?bytes="+DOWNLOAD_BYTES+"&kvpn="+System.nanoTime());long downloadStart=System.nanoTime();int downloaded=0;
   try{success(down);try(InputStream input=down.getInputStream()){byte[] buffer=new byte[65536];while(downloaded<DOWNLOAD_BYTES){check();int count=input.read(buffer,0,Math.min(buffer.length,DOWNLOAD_BYTES-downloaded));if(count<0)throw new IOException("Download ended early. Retry the test.");downloaded+=count;used+=count;liveDownload=mbps(downloaded,System.nanoTime()-downloadStart);progress(listener,"Testing download…",15+(int)(55L*downloaded/DOWNLOAD_BYTES),false);}}}finally{down.disconnect();active=null;}
   check();liveDownload=Double.NaN;result=new Result(result.latencyMs,mbps(downloaded,System.nanoTime()-downloadStart),Double.NaN);progress(listener,"Testing upload…",70,true);
   stage="Upload";HttpURLConnection up=open("/__up?bytes="+UPLOAD_BYTES);long uploadStart=System.nanoTime();
   try{up.setRequestMethod("POST");up.setDoOutput(true);up.setFixedLengthStreamingMode(UPLOAD_BYTES);up.setRequestProperty("Content-Type","application/octet-stream");byte[] buffer=new byte[65536];new java.security.SecureRandom().nextBytes(buffer);
    try(OutputStream output=up.getOutputStream()){int uploaded=0;while(uploaded<UPLOAD_BYTES){check();int count=Math.min(buffer.length,UPLOAD_BYTES-uploaded);output.write(buffer,0,count);uploaded+=count;used+=count;progress(listener,"Testing upload…",70+(int)(29L*uploaded/UPLOAD_BYTES),false);}output.flush();}
    progress(listener,"Waiting for upload response…",99,true);success(up);try(InputStream input=up.getInputStream()){int count;byte[] bufferReply=new byte[4096];int reply=0;while((count=input.read(bufferReply))!=-1){check();used+=count;if((reply+=count)>65536)throw new IOException("Unexpected upload response.");}}
   }finally{up.disconnect();active=null;}
   check();result=new Result(result.latencyMs,result.downloadMbps,mbps(UPLOAD_BYTES,System.nanoTime()-uploadStart));progress(listener,"Complete · quick estimate to Cloudflare",100,true);return result;
  }catch(IOException e){check();if(e instanceof SocketTimeoutException||"timeout".equalsIgnoreCase(e.getMessage()))throw new IOException(stage+" timed out. Try the test again.");throw e;}finally{timer.shutdownNow();HttpURLConnection c=active;if(c!=null)c.disconnect();active=null;}
 }
 @Override public void close(){if(!canceled.compareAndSet(false,true))return;HttpURLConnection c=active;if(c!=null){Thread closer=new Thread(c::disconnect,"kvpn-speed-cancel");closer.setDaemon(true);closer.start();}}
}
