package com.kvpn.app;
import android.test.InstrumentationTestCase;
import com.kvpn.kvpnengine.Kvpnengine;
/** Loads the real JNI library and verifies invalid input fails before opening a VPN. */
public final class FreeEngineDeviceTest extends InstrumentationTestCase {
 public void testNativeBridgeRejectsInvalidConfiguration()throws Exception {
  try{Kvpnengine.start("{invalid",-1,fd->false,"[{\"Name\":\"test\",\"Index\":1,\"MTU\":1280,\"Addresses\":[\"192.0.2.1/24\"]}]","test");fail("Invalid native configuration accepted");}catch(Exception expected){assertNotNull(expected.getMessage());}
 }
}
