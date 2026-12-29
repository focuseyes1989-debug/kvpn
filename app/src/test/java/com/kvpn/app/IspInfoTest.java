package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class IspInfoTest {
 @Test public void separatesAsnAndHidesPrivateExit()throws Exception{
  IspInfo info=IspInfo.parse("{\"org\":\"AS1234 Example Telecom\",\"country\":\"MM\",\"city\":\"Myawaddy\",\"ip\":\"2001:db8::1\"}",77);
  assertEquals("Example Telecom",info.provider);assertEquals("AS1234",info.asn);
  assertTrue(info.addressLabel(false).contains("2001:db8::1"));assertFalse(info.addressLabel(true).contains("2001:db8::1"));
  assertTrue(info.location.contains("Myawaddy"));assertEquals(77,info.ms);
 }
 @Test public void handlesMissingFields()throws Exception{
  IspInfo info=IspInfo.parse("{\"ip\":\"192.0.2.4\",\"org\":\"Test ISP\"}",4);
  assertEquals("",info.asn);assertEquals("Test ISP",info.provider);assertEquals("",info.location);
 }
 @Test(expected=java.io.IOException.class) public void rejectsError()throws Exception{IspInfo.parse("{\"error\":true}",0);}
}
