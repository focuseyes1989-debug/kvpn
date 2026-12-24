package com.kvpn.app;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

/** Authenticated loopback SOCKS dialer used only by Tor's relay connections.
 * Connector must bind/protect every outbound socket on the physical network.
 * App traffic has no route to this dialer; it uses the separate Tor SOCKS port.
 */
final class TorDialProxy implements AutoCloseable {
 interface Connector { Socket connect(String host,int port)throws IOException; }
 private final Connector connector;
 private final ServerSocket listener;
 private final ExecutorService clients=new ThreadPoolExecutor(0,32,20,TimeUnit.SECONDS,new SynchronousQueue<>(),r->{Thread t=new Thread(r,"tor-dial");t.setDaemon(true);return t;});
 private final Semaphore connections=new Semaphore(16);
 private final Set<Socket> sockets=ConcurrentHashMap.newKeySet();
 private final String password=UUID.randomUUID().toString();
 private volatile boolean closed;
 TorDialProxy(Connector connector)throws IOException {
  this.connector=connector;listener=new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"));
  Thread accept=new Thread(()->{while(!closed)try{Socket s=listener.accept();sockets.add(s);if(closed){drop(s);break;}if(!connections.tryAcquire()){drop(s);continue;}try{clients.execute(()->{try{serve(s);}finally{connections.release();}});}catch(RejectedExecutionException full){connections.release();drop(s);}}catch(IOException error){if(!closed)close();}},"tor-dial-accept");accept.setDaemon(true);accept.start();
 }
 int port(){return listener.getLocalPort();}
 String password(){return password;}
 private static int byteAt(InputStream in)throws IOException {int value=in.read();if(value<0)throw new EOFException();return value;}
 private static byte[] read(InputStream in,int size)throws IOException {byte[] b=new byte[size];new DataInputStream(in).readFully(b);return b;}
 private void serve(Socket local){
  Socket remote=null;
  try {
   local.setTcpNoDelay(true);local.setSoTimeout(10000);InputStream in=local.getInputStream();OutputStream out=local.getOutputStream();
   if(byteAt(in)!=5)return;int n=byteAt(in);boolean auth=false;for(byte method:read(in,n))if(method==2)auth=true;
   out.write(new byte[]{5,(byte)(auth?2:255)});out.flush();if(!auth)return;
   if(byteAt(in)!=1)return;String user=new String(read(in,byteAt(in)),StandardCharsets.UTF_8);byte[] supplied=read(in,byteAt(in));
   boolean valid=user.equals("kvpn")&&MessageDigest.isEqual(supplied,password.getBytes(StandardCharsets.UTF_8));out.write(new byte[]{1,(byte)(valid?0:1)});out.flush();if(!valid)return;
   if(byteAt(in)!=5||byteAt(in)!=1||byteAt(in)!=0)return;int kind=byteAt(in);String host;
   if(kind==1)host=InetAddress.getByAddress(read(in,4)).getHostAddress();
   else if(kind==4)host=InetAddress.getByAddress(read(in,16)).getHostAddress();
   else if(kind==3)host=new String(read(in,byteAt(in)),StandardCharsets.US_ASCII);
   else return;
   int port=(byteAt(in)<<8)|byteAt(in);if(port==0||host.isEmpty())return;
   remote=connector.connect(host,port);remote.setTcpNoDelay(true);sockets.add(remote);if(closed)return;
   out.write(new byte[]{5,0,0,1,0,0,0,0,0,0});out.flush();local.setSoTimeout(0);remote.setSoTimeout(0);
   final Socket target=remote;
   Future<?> reverse=clients.submit(()->{try{copy(target.getInputStream(),local.getOutputStream());local.shutdownOutput();}catch(IOException failed){drop(local);drop(target);}});
   try{copy(in,remote.getOutputStream());remote.shutdownOutput();reverse.get();}catch(Exception ignored){reverse.cancel(true);}
  }catch(IOException|RejectedExecutionException ignored){}finally{drop(local);if(remote!=null)drop(remote);}
 }
 private static void copy(InputStream in,OutputStream out)throws IOException {byte[] buffer=new byte[65536];int count;while((count=in.read(buffer))!=-1){out.write(buffer,0,count);}}
 private void drop(Socket socket){sockets.remove(socket);try{socket.close();}catch(IOException ignored){}}
 @Override public void close(){closed=true;try{listener.close();}catch(IOException ignored){}for(Socket s:sockets)drop(s);clients.shutdownNow();}
}
