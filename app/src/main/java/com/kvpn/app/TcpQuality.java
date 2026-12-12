package com.kvpn.app;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/** UI-only bounded reachability samples. Never authenticates or claims VPN throughput. */
final class TcpQuality implements AutoCloseable {
 static final long FAILED=-1,TESTING=-2,UNAVAILABLE=-3;
 private final ExecutorService pool=Executors.newFixedThreadPool(4,r->{Thread t=new Thread(r,"proxy-quality");t.setDaemon(true);return t;});
 private final Map<String,Long> results=new ConcurrentHashMap<>();
 private volatile boolean closed;
 long value(String key){return results.getOrDefault(key,TESTING);}
 boolean closed(){return closed;}
 void request(String key,Callable<Long> probe,Runnable changed){
  if(closed||results.putIfAbsent(key,TESTING)!=null)return;
  try{pool.submit(()->{long value=UNAVAILABLE;try{if(!closed)value=probe.call();}catch(Exception ignored){}if(!closed){results.put(key,value);changed.run();}});}catch(RejectedExecutionException ignored){}
 }
 static int strength(long ms){return ms<0?0:ms<=150?4:ms<=300?2:1;}
 static String label(long ms){return ms==TESTING?"Testing TCP…":ms==UNAVAILABLE?"Not tested":ms<0?"TCP unreachable":"TCP "+ms+" ms";}
 static long measure(String host,int port)throws Exception{
  if(port<1||port>65535)return FAILED;
  InetAddress target=null;for(InetAddress a:InetAddress.getAllByName(host))if(a instanceof Inet4Address&&GateDirectory.publicIp(a.getHostAddress())){target=a;break;}if(target==null)return FAILED;
  if(Thread.currentThread().isInterrupted())return FAILED;
  try(Socket socket=new Socket()){long start=System.nanoTime();socket.connect(new InetSocketAddress(target,port),1200);return Math.max(1,TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));}catch(java.io.IOException e){return FAILED;}
 }
 public void close(){closed=true;pool.shutdownNow();}
}
