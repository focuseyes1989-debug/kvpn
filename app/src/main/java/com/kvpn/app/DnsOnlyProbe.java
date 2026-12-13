package com.kvpn.app;
import java.net.*;
final class DnsOnlyProbe {
 static boolean verify(android.net.Network network)throws Exception {
  byte[] query={0,0,1,0,0,1,0,0,0,0,0,0,7,101,120,97,109,112,108,101,3,99,111,109,0,0,1,0,1};
  int id=new java.security.SecureRandom().nextInt(65536);query[0]=(byte)(id>>8);query[1]=(byte)id;
  try(DatagramSocket socket=new DatagramSocket()){network.bindSocket(socket);socket.setSoTimeout(4000);socket.connect(InetAddress.getByName("172.29.91.2"),53);socket.send(new DatagramPacket(query,query.length));byte[] bytes=new byte[4096];DatagramPacket result=new DatagramPacket(bytes,bytes.length);socket.receive(result);return result.getLength()>=12&&bytes[0]==query[0]&&bytes[1]==query[1]&&(bytes[2]&128)!=0&&(bytes[3]&15)==0&&((bytes[6]&255)*256+(bytes[7]&255))>0;}
 }
 private DnsOnlyProbe(){}
}
