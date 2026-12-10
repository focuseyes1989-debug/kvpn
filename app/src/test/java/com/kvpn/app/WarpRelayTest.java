package com.kvpn.app;

import org.junit.Test;
import java.net.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

public class WarpRelayTest {
    @Test public void forwardsRealUdpAndPreservesPayloadWhileTranslatingReservedBytes()throws Exception {
        InetAddress loop=InetAddress.getByName("127.0.0.1");AtomicBoolean protectedSocket=new AtomicBoolean();
        try(DatagramSocket server=new DatagramSocket(new InetSocketAddress(loop,0));
            DatagramSocket client=new DatagramSocket(new InetSocketAddress(loop,0));
            WarpRelay relay=new WarpRelay(socket->{protectedSocket.set(true);return true;},"127.0.0.1:"+server.getLocalPort(),new byte[]{12,34,(byte)245})){
            server.setSoTimeout(3000);client.setSoTimeout(3000);
            int relayPort=Integer.parseInt(relay.endpoint().split(":")[1]);
            byte[] outgoing={1,0,0,0,9,8,7,6};client.send(new DatagramPacket(outgoing,outgoing.length,loop,relayPort));
            DatagramPacket request=new DatagramPacket(new byte[256],256);server.receive(request);
            assertTrue(protectedSocket.get());assertArrayEquals(new byte[]{1,12,34,(byte)245,9,8,7,6},Arrays.copyOf(request.getData(),request.getLength()));
            byte[] response={2,12,34,(byte)245,6,7,8,9};server.send(new DatagramPacket(response,response.length,request.getSocketAddress()));
            DatagramPacket incoming=new DatagramPacket(new byte[256],256);client.receive(incoming);
            assertArrayEquals(new byte[]{2,0,0,0,6,7,8,9},Arrays.copyOf(incoming.getData(),incoming.getLength()));
        }
    }
    @Test(expected=java.io.IOException.class) public void refusesAnUnprotectedUpstreamSocket()throws Exception {
        try(WarpRelay ignored=new WarpRelay(socket->false,"127.0.0.1:12345",new byte[]{1,2,3})){}
    }
}
