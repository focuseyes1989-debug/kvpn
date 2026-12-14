package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class TorDialProxyTest {
 private Socket client(TorDialProxy p)throws Exception{Socket s=new Socket("127.0.0.1",p.port());s.setSoTimeout(3000);return s;}
 private void authenticate(Socket s,String password)throws Exception{
  OutputStream out=s.getOutputStream();DataInputStream in=new DataInputStream(s.getInputStream());out.write(new byte[]{5,1,2});assertEquals(5,in.readUnsignedByte());assertEquals(2,in.readUnsignedByte());byte[] pass=password.getBytes(StandardCharsets.UTF_8);out.write(1);out.write(4);out.write("kvpn".getBytes(StandardCharsets.UTF_8));out.write(pass.length);out.write(pass);assertEquals(1,in.readUnsignedByte());assertEquals(0,in.readUnsignedByte());
 }
 @Test public void rejectsUnauthenticatedClientsWithoutDialing()throws Exception{
  AtomicInteger calls=new AtomicInteger();try(TorDialProxy p=new TorDialProxy((h,port)->{calls.incrementAndGet();throw new IOException();});Socket s=client(p)){
   s.getOutputStream().write(new byte[]{5,1,0});assertEquals(5,s.getInputStream().read());assertEquals(255,s.getInputStream().read());assertEquals(-1,s.getInputStream().read());assertEquals(0,calls.get());
  }
 }
 @Test public void authenticatedConnectUsesProtectedConnectorAndRelaysBothWays()throws Exception{
  try(ServerSocket echo=new ServerSocket(0,1,InetAddress.getLoopbackAddress())){
   FutureTask<Void> reply=new FutureTask<>(()->{try(Socket s=echo.accept()){byte[] b=new byte[4];new DataInputStream(s.getInputStream()).readFully(b);assertArrayEquals(new byte[]{1,2,3,4},b);s.getOutputStream().write(new byte[]{9,8,7});Thread.sleep(100);}return null;});new Thread(reply).start();
   AtomicInteger calls=new AtomicInteger();try(TorDialProxy p=new TorDialProxy((host,port)->{assertEquals("8.8.8.8",host);assertEquals(443,port);calls.incrementAndGet();return new Socket("127.0.0.1",echo.getLocalPort());});Socket s=client(p)){
    authenticate(s,p.password());s.getOutputStream().write(new byte[]{5,1,0,1,8,8,8,8,1,(byte)187});byte[] result=new byte[10];new DataInputStream(s.getInputStream()).readFully(result);assertEquals(0,result[1]);s.getOutputStream().write(new byte[]{1,2,3,4});byte[] b=new byte[3];new DataInputStream(s.getInputStream()).readFully(b);assertArrayEquals(new byte[]{9,8,7},b);assertEquals(1,calls.get());reply.get(3,TimeUnit.SECONDS);
   }
  }
 }
 @Test public void closeStopsPendingHandshake()throws Exception{
  TorDialProxy p=new TorDialProxy((h,port)->{throw new IOException();});try(Socket s=client(p)){s.getOutputStream().write(5);p.close();try{assertEquals(-1,s.getInputStream().read());}catch(SocketException expected){assertTrue(s.isConnected());}}finally{p.close();}
 }
}
