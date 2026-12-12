package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
public final class TcpQualityTest {
 @Test public void signalThresholdsAndUnavailableStatesAreDistinct(){assertEquals(4,TcpQuality.strength(150));assertEquals(2,TcpQuality.strength(151));assertEquals(2,TcpQuality.strength(300));assertEquals(1,TcpQuality.strength(301));assertEquals(0,TcpQuality.strength(TcpQuality.FAILED));assertEquals("Not tested",TcpQuality.label(TcpQuality.UNAVAILABLE));assertEquals("TCP unreachable",TcpQuality.label(TcpQuality.FAILED));assertEquals("TCP 42 ms",TcpQuality.label(42));}
 @Test public void duplicateRowsScheduleOnlyOneProbe()throws Exception{try(TcpQuality q=new TcpQuality()){AtomicInteger calls=new AtomicInteger();CountDownLatch done=new CountDownLatch(1);q.request("SG",()->{calls.incrementAndGet();return 42L;},done::countDown);q.request("SG",()->{calls.incrementAndGet();return 99L;},done::countDown);assertTrue(done.await(2,TimeUnit.SECONDS));assertEquals(1,calls.get());assertEquals(42,q.value("SG"));}}
 @Test public void closedSessionDoesNotPublishLateResults()throws Exception{TcpQuality q=new TcpQuality();CountDownLatch started=new CountDownLatch(1),finished=new CountDownLatch(1);AtomicInteger published=new AtomicInteger();q.request("JP",()->{started.countDown();try{new CountDownLatch(1).await();return 1L;}finally{finished.countDown();}},published::incrementAndGet);assertTrue(started.await(2,TimeUnit.SECONDS));q.close();assertTrue(finished.await(2,TimeUnit.SECONDS));assertTrue(q.closed());assertEquals(0,published.get());}
 @Test public void refusesPrivateEndpointWithoutConnecting()throws Exception{assertEquals(TcpQuality.FAILED,TcpQuality.measure("127.0.0.1",443));}
}
