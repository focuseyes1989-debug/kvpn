package com.kvpn.app;

import android.content.*;
import android.net.Network;
import android.net.VpnService;
import android.os.*;
import org.torproject.jni.TorService;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Bound C Tor daemon shares :free with the single Go TUN engine.
 * Tor's relay sockets use an authenticated, protected physical-network dialer.
 */
final class TorSession implements AutoCloseable {
 private final Context context;
 private final TorDialProxy dialer;
 private final int relayPort;
 private final String relayPassword;
 private final CountDownLatch bound=new CountDownLatch(1);
 private volatile TorService service;
 private volatile boolean closed;
 private boolean binding;
 private final ServiceConnection connection=new ServiceConnection(){
  public void onServiceConnected(ComponentName name,IBinder binder){service=((TorService.LocalBinder)binder).getService();bound.countDown();}
  public void onServiceDisconnected(ComponentName name){service=null;}
  public void onNullBinding(ComponentName name){bound.countDown();}
 };
 TorSession(VpnService owner,Network network,boolean viaWarp)throws Exception {
  context=owner;
  dialer=viaWarp?null:new TorDialProxy((host,port)->{
   IOException last=new IOException("Tor relay unreachable");
   // DNS is explicitly on the physical network; no Tor bootstrap DNS loop.
   for(InetAddress address:network.getAllByName(host)){
    if(!(address instanceof Inet4Address)||!GateDirectory.publicIp(address.getHostAddress()))continue;
    Socket socket=new Socket();
    try{if(!owner.protect(socket))throw new IOException("Tor socket protection failed");network.bindSocket(socket);socket.connect(new InetSocketAddress(address,port),10000);return socket;}
    catch(IOException failure){last=failure;socket.close();}
   }
   throw last;
  });
  if(viaWarp){try(ServerSocket reservation=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){relayPort=reservation.getLocalPort();}relayPassword=java.util.UUID.randomUUID().toString();}
  else{relayPort=dialer.port();relayPassword=dialer.password();}
  try {
   String config="ClientOnly 1\nSocksPort 127.0.0.1:auto IsolateSOCKSAuth\nHTTPTunnelPort 0\nSocksPolicy accept 127.0.0.1\nSocksPolicy reject *\nClientUseIPv6 0\nSocks5Proxy 127.0.0.1:"+relayPort+"\nSocks5ProxyUsername kvpn\nSocks5ProxyPassword "+relayPassword+"\nSafeLogging 1\nLog notice stdout\n";
   try(FileOutputStream out=new FileOutputStream(TorService.getTorrc(owner))){out.write(config.getBytes(StandardCharsets.UTF_8));}
   binding=context.bindService(new Intent(context,TorService.class),connection,Context.BIND_AUTO_CREATE);
   if(!binding)throw new IOException("Could not start Tor service");
  }catch(Exception error){close();throw error;}
 }
 int relayPort(){return relayPort;}
 String relayPassword(){return relayPassword;}
 int awaitPort(BooleanSupplier active)throws Exception {
  long deadline=SystemClock.elapsedRealtime()+20000;
  while(!closed&&active.getAsBoolean()&&SystemClock.elapsedRealtime()<deadline){
   bound.await(250,TimeUnit.MILLISECONDS);TorService s=service;
   if(s!=null&&s.getTorControlConnection()!=null){String listeners=s.getInfo("net/listeners/socks");if(listeners!=null){java.util.regex.Matcher port=java.util.regex.Pattern.compile("127\\.0\\.0\\.1:(\\d+)").matcher(listeners);if(port.find())return Integer.parseInt(port.group(1));}}
   Thread.sleep(100);
  }
  throw new IOException("Tor could not start. Tap Connect to retry.");
 }
 boolean bootstrap(BooleanSupplier active,Consumer<String> progress,long timeout)throws Exception {
  long deadline=SystemClock.elapsedRealtime()+timeout;
  while(!closed&&active.getAsBoolean()&&SystemClock.elapsedRealtime()<deadline){
   TorService s=service;if(s==null)throw new IOException("Tor service stopped. Tap Connect to retry.");
   String phase=s.getInfo("status/bootstrap-phase");
   if(phase!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("PROGRESS=(\\d{1,3})").matcher(phase);if(m.find()){int percent=Integer.parseInt(m.group(1));if(percent==100)return true;progress.accept("Connecting Tor · "+percent+"%");}}
   Thread.sleep(1000);
  }
  return false;
 }
 @Override public void close(){
  if(closed)return;closed=true;
  if(binding){binding=false;try{context.unbindService(connection);}catch(IllegalArgumentException ignored){}}
  if(dialer!=null)dialer.close();service=null;
 }
}
