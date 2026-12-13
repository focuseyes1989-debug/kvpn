package com.kvpn.app;
import org.junit.Test;import static org.junit.Assert.*;
public class ConnectionMonitorPolicyTest {
 @Test public void backgroundSuppressesUnchangedTelemetryButNeverHidesTransitions(){
  assertFalse(ConnectionMonitorPolicy.publish(false,"CONNECTED","CONNECTED"));
  assertTrue(ConnectionMonitorPolicy.publish(false,"CONNECTED","ERROR"));
  assertTrue(ConnectionMonitorPolicy.publish(true,"CONNECTED","CONNECTED"));
 }
 @Test public void screenOffAndExpiredOrLostUiLeaseUseQuietCadence(){
  assertFalse(ConnectionMonitorPolicy.visible(100,200,false));assertFalse(ConnectionMonitorPolicy.visible(200,200,true));assertFalse(ConnectionMonitorPolicy.visible(201,200,true));assertTrue(ConnectionMonitorPolicy.visible(100,200,true));
  assertEquals(30000,ConnectionMonitorPolicy.delay(false,false));assertEquals(2000,ConnectionMonitorPolicy.delay(false,true));assertEquals(1000,ConnectionMonitorPolicy.delay(true,false));
 }
}
