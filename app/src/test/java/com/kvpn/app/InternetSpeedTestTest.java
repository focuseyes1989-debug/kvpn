package com.kvpn.app;
import org.junit.Test;import static org.junit.Assert.*;import java.io.*;import java.net.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;
public class InternetSpeedTestTest {
 static class Fake extends HttpURLConnection {
  boolean closed;int code=200;int uploaded;boolean shortBody;Runnable reading,writing;CountDownLatch blocked;
  Fake(URL url){super(url);}public void connect(){}public boolean usingProxy(){return false;}public void disconnect(){closed=true;if(blocked!=null)blocked.countDown();}
  public int getResponseCode(){return code;}
  public InputStream getInputStream(){int length=url.getPath().equals("/__up")?0:Integer.parseInt(url.getQuery().split("[=&]")[1]);if(shortBody)length=Math.min(length,1024);final int size=length;return new InputStream(){int remaining=size;public int read()throws IOException{byte[] b=new byte[1];return read(b,0,1)<0?-1:0;}public int read(byte[] bytes,int offset,int length)throws IOException{if(blocked!=null){try{blocked.await(2,TimeUnit.SECONDS);}catch(InterruptedException e){throw new InterruptedIOException();}throw new IOException("closed");}if(reading!=null)reading.run();if(remaining==0)return -1;int count=Math.min(length,remaining);Arrays.fill(bytes,offset,offset+count,(byte)7);remaining-=count;return count;}};}
  public OutputStream getOutputStream(){return new OutputStream(){public void write(int b){uploaded++;if(writing!=null)writing.run();}public void write(byte[] b,int o,int n){uploaded+=n;if(writing!=null)writing.run();}};}
 }
 @Test public void usesDecimalMegabitsPerSecond(){assertEquals(8d,InternetSpeedTest.mbps(1000000,1000000000L),.00001);assertTrue(Double.isNaN(InternetSpeedTest.mbps(1,0)));}
 @Test public void boundedPayloadsCompleteOnlyAfterUploadResponse()throws Exception{
  List<Fake> requests=new ArrayList<>();InternetSpeedTest test=new InternetSpeedTest(url->{Fake c=new Fake(url);requests.add(c);return c;},()->true);
  InternetSpeedTest.Result result=test.run((phase,percent,r,bytes)->{assertTrue(bytes<=InternetSpeedTest.DOWNLOAD_BYTES+InternetSpeedTest.UPLOAD_BYTES);});
  assertEquals(5,requests.size());assertEquals(InternetSpeedTest.UPLOAD_BYTES,requests.get(4).uploaded);assertEquals("POST",requests.get(4).getRequestMethod());assertTrue(result.downloadMbps>0);assertTrue(result.uploadMbps>0);for(Fake c:requests){assertTrue(c.closed);assertFalse(c.getInstanceFollowRedirects());}
 }
 @Test public void cancelBeforeStartSendsNoTraffic()throws Exception{
  AtomicInteger opens=new AtomicInteger();InternetSpeedTest t=new InternetSpeedTest(url->{opens.incrementAndGet();return new Fake(url);},()->true);t.close();try{t.run((p,n,r,b)->{});fail();}catch(InterruptedIOException expected){}assertEquals(0,opens.get());
 }
 @Test public void routeChangeStopsUploadAndDoesNotProduceMixedResult()throws Exception{
  AtomicBoolean valid=new AtomicBoolean(true);List<Fake> requests=new ArrayList<>();InternetSpeedTest t=new InternetSpeedTest(url->{Fake c=new Fake(url);if(url.getPath().equals("/__up"))c.writing=()->valid.set(false);requests.add(c);return c;},valid::get);
  try{t.run((p,n,r,b)->{});fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("Connection changed"));}assertTrue(requests.get(4).uploaded<InternetSpeedTest.UPLOAD_BYTES);for(Fake c:requests)assertTrue(c.closed);
 }
 @Test public void incompleteDownloadCannotBeReportedAsValidSpeed()throws Exception{
  AtomicBoolean preview=new AtomicBoolean();InternetSpeedTest t=new InternetSpeedTest(url->{Fake c=new Fake(url);c.shortBody=url.getQuery().startsWith("bytes="+InternetSpeedTest.DOWNLOAD_BYTES);if(c.shortBody)c.reading=()->{try{Thread.sleep(220);}catch(InterruptedException ignored){}};return c;},()->true);
  try{t.run((p,n,r,b)->{if(!Double.isNaN(r.liveDownloadMbps)){preview.set(true);assertTrue("Live speed is not a completed result",Double.isNaN(r.downloadMbps));}});fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("ended early"));}assertTrue(preview.get());assertTrue(Double.isNaN(t.result().downloadMbps));
 }
 @Test public void serverFailureDoesNotProduceUploadResult()throws Exception{
  AtomicBoolean complete=new AtomicBoolean();InternetSpeedTest t=new InternetSpeedTest(url->{Fake c=new Fake(url);if(url.getPath().equals("/__up"))c.code=500;return c;},()->true);try{t.run((p,n,r,b)->{if(n==100)complete.set(true);});fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("HTTP 500"));}assertFalse(complete.get());
 }
 @Test public void deadlineClosesBlockedNetworkRead()throws Exception{
  InternetSpeedTest t=new InternetSpeedTest(url->{Fake c=new Fake(url);c.blocked=new CountDownLatch(1);return c;},()->true,100);long start=System.nanoTime();try{t.run((p,n,r,b)->{});fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("timed out"));}assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)<1800);
 }
}
