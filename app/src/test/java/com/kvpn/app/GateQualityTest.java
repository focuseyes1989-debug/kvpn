package com.kvpn.app;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class GateQualityTest {
 private GateDirectory.Server server(String ip,String country,long score){return new GateDirectory.Server(ip,country,score,"");}
 @Test public void autoRanksMeasuredCountryBeforeDirectoryScore()throws Exception{
  var jp=server("8.8.8.8","JP",1000);var us=server("1.1.1.1","US",100);var all=Arrays.asList(jp,us);
  var result=GateQuality.scanWithProbe(all,null,s->s.country.equals("JP")?300:40,()->false);
  assertEquals("US",result.ordered(all,null,5).get(0).country);assertEquals("TCP 40 ms",result.label("US",all));
 }
 @Test public void manualChoiceNeverSwitchesCountry()throws Exception{
  var all=Arrays.asList(server("8.8.8.8","JP",100),server("1.1.1.1","US",1000));
  var result=GateQuality.scanWithProbe(all,"JP",s->20,()->false);
  assertEquals(1,result.ordered(all,"JP",5).size());assertEquals("JP",result.ordered(all,"JP",5).get(0).country);
 }
 @Test public void failedTcpUsesDirectoryFallbackWithoutClaimingSpeed()throws Exception{
  var all=Arrays.asList(server("8.8.8.8","JP",100),server("1.1.1.1","US",1000));
  var result=GateQuality.scanWithProbe(all,null,s->{throw new java.io.IOException("unreachable");},()->false);
  assertEquals("TCP unreachable",result.label("JP",all));assertEquals("US",result.ordered(all,null,5).get(0).country);
 }
 @Test public void canceledAndUdpAreNotMeasured()throws Exception{
  var all=Arrays.asList(server("8.8.8.8","JP",100));
  assertEquals("Not tested",GateQuality.scanWithProbe(all,null,s->20,()->true).label("JP",all));
  assertEquals("Not tested",GateQuality.scanWithProbe(all,null,s->-2,()->false).label("JP",all));
 }
 @Test public void autoKeepsBackupCountries()throws Exception{
  var all=Arrays.asList(server("8.8.8.8","JP",100),server("9.9.9.9","JP",90),server("1.1.1.1","US",50));
  var result=GateQuality.scanWithProbe(all,null,s->20,()->false);var chosen=result.ordered(all,null,2);
  assertEquals(2,chosen.size());assertNotEquals(chosen.get(0).country,chosen.get(1).country);
 }
}
