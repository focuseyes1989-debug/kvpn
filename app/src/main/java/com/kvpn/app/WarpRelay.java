package com.kvpn.app;

import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Supplies WARP's three reserved header bytes without changing WireGuard encryption.
 * Both sockets are local to this device; the upstream socket is explicitly protected from the VPN.
 */
final class WarpRelay implements AutoCloseable {
    interface SocketProtector { boolean protect(DatagramSocket socket); }
    private final DatagramSocket local, upstream;
    private final byte[] reserved;
    private final AtomicBoolean open=new AtomicBoolean(true);
    private volatile SocketAddress client;
    private final java.util.concurrent.atomic.AtomicLong sent=new java.util.concurrent.atomic.AtomicLong(),received=new java.util.concurrent.atomic.AtomicLong();
    WarpRelay(SocketProtector protector,String endpoint,byte[] reserved)throws Exception {
        this.reserved=reserved.clone();
        local=new DatagramSocket(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0));
        upstream=new DatagramSocket();
        try {
            if(!protector.protect(upstream))throw new IOException("Cannot protect WARP transport socket.");
            int split=endpoint.lastIndexOf(':');String host=endpoint.substring(0,split).replace("[", "").replace("]", "");
            upstream.connect(InetAddress.getByName(host),Integer.parseInt(endpoint.substring(split+1)));
            Thread outgoing=new Thread(this::outgoing,"kvpn-warp-out"); outgoing.setDaemon(true);outgoing.start();
            Thread incoming=new Thread(this::incoming,"kvpn-warp-in");incoming.setDaemon(true);incoming.start();
        }catch(Exception e){close();throw e;}
    }
    String endpoint(){return "127.0.0.1:"+local.getLocalPort();}
    private void outgoing(){
        byte[] buffer=new byte[65535];DatagramPacket packet=new DatagramPacket(buffer,buffer.length);
        while(open.get())try{
            packet.setLength(buffer.length);local.receive(packet);client=packet.getSocketAddress();
            if(packet.getLength()>=4){buffer[1]=reserved[0];buffer[2]=reserved[1];buffer[3]=reserved[2];}
            upstream.send(new DatagramPacket(buffer,packet.getLength()));
            sent.incrementAndGet();
        }catch(IOException e){if(open.get())close();}
    }
    private void incoming(){
        byte[] buffer=new byte[65535];DatagramPacket packet=new DatagramPacket(buffer,buffer.length);
        while(open.get())try{
            packet.setLength(buffer.length);upstream.receive(packet);SocketAddress destination=client;if(destination==null)continue;
            if(packet.getLength()>=4){buffer[1]=0;buffer[2]=0;buffer[3]=0;}
            local.send(new DatagramPacket(buffer,packet.getLength(),destination));
            received.incrementAndGet();
        }catch(IOException e){if(open.get())close();}
    }
    @Override public void close(){open.set(false);local.close();upstream.close();}
    long sentPackets(){return sent.get();}
    long receivedPackets(){return received.get();}
}
