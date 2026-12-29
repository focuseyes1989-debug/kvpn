package com.kvpn.app;
import org.junit.Test;import static org.junit.Assert.*;import java.io.IOException;import java.util.*;
public class WarpFirstSetupPolicyTest {
 static final class Ops implements WarpFirstSetupPolicy.Operations {
  List<Integer> budgets=new ArrayList<>();long now;boolean canceled,committed;int registered,stopped;int readySlot=3;String readyRoute="188.114.98.1:1701",personalRoute="188.114.99.1:500",committedProfile,committedRoute;boolean failPersonal,registrationFails,cancelProbe,cancelRegistration;List<String> events=new ArrayList<>();
  public String setupProfile(int slot){return "PUBLIC-SETUP-"+slot;}
  public boolean probe(String p,String r,int budget,boolean personal,int slot){budgets.add(budget);events.add((personal?"personal:":"setup:"+slot+":")+r);boolean ok=personal?!failPersonal&&r.equals(personalRoute):slot==readySlot&&r.equals(readyRoute);now+=ok?1:budget;if(cancelProbe)canceled=true;return ok;}
  public String register(int budget)throws Exception{assertTrue(budget>0);registered++;events.add("register");if(cancelRegistration)canceled=true;if(registrationFails)throw new IOException("test network");now+=5;return "PRIVATE-NEW";}
  public void stop(){stopped++;events.add("stop");}
  public void commit(String p,String r){assertEquals("PRIVATE-NEW",p);assertFalse(canceled);committed=true;committedProfile=p;committedRoute=r;}
  WarpFirstSetupPolicy.Result run(long budget)throws Exception{return WarpFirstSetupPolicy.connect("188.114.98.205:4500",0,true,budget,()->now,()->canceled,this);}
 }
 @Test public void rotatesProfilesAndPortsThenRechecksPersonalRoute()throws Exception{
  Ops o=new Ops();var result=o.run(120000);assertEquals(3,result.setupSlot);assertEquals("188.114.99.1:500",result.route);assertEquals(1,o.registered);assertTrue(o.committed);assertEquals("PRIVATE-NEW",o.committedProfile);assertTrue(o.events.contains("setup:0:188.114.99.1:500"));assertTrue(o.events.contains("setup:3:188.114.98.1:1701"));assertTrue(o.events.contains("personal:188.114.98.1:1701"));assertTrue(o.events.contains("personal:188.114.99.1:500"));
 }
 @Test public void allFourSlotsAreUniqueAndSelectionWraps(){assertEquals(List.of(2,3,0,1),WarpFirstSetupPolicy.slots(2));assertEquals(List.of(0,1,2,3),WarpFirstSetupPolicy.slots(99));}
 @Test public void portDiversityIsEarlyAndRoutesAreUnique(){var r=WarpFirstSetupPolicy.routes("188.114.98.205:4500",true);assertEquals("188.114.99.1:500",r.get(0));assertTrue(r.indexOf("188.114.98.1:1701")<4);assertTrue(r.indexOf("162.159.195.88:2408")<5);assertEquals(r.size(),new HashSet<>(r).size());}
 @Test public void manualRouteNeverChangesPorts()throws Exception{Ops o=new Ops();o.readySlot=2;o.readyRoute=o.personalRoute="188.114.98.1:1701";var r=WarpFirstSetupPolicy.connect(o.readyRoute,0,false,120000,()->o.now,()->false,o);assertEquals(o.readyRoute,r.route);for(String e:o.events)if(e.startsWith("setup:")||e.startsWith("personal:"))assertTrue(e.endsWith(o.readyRoute));assertTrue(WarpFirstSetupPolicy.routes("bad:0",false).isEmpty());}
 @Test public void unverifiedSetupNeverRegistersOrSaves()throws Exception{Ops o=new Ops();o.readySlot=-1;try{o.run(40000);fail();}catch(IOException expected){}assertEquals(0,o.registered);assertFalse(o.committed);assertTrue(o.stopped>0);assertTrue(o.now<=40000);}
 @Test public void failedPersonalRoutesNeverPromotePublicSetup()throws Exception{Ops o=new Ops();o.failPersonal=true;try{o.run(120000);fail();}catch(IOException expected){}assertEquals(1,o.registered);assertFalse(o.committed);assertTrue(o.stopped>0);}
 @Test public void cancellationDuringProbePreventsRegistration()throws Exception{Ops o=new Ops();o.cancelProbe=true;try{o.run(120000);fail();}catch(InterruptedException expected){}assertEquals(0,o.registered);assertFalse(o.committed);assertTrue(o.stopped>0);}
 @Test public void cancellationDuringRegistrationCannotSaveOrProbePersonal()throws Exception{Ops o=new Ops();o.cancelRegistration=true;try{o.run(120000);fail();}catch(InterruptedException expected){}assertEquals(1,o.registered);assertFalse(o.committed);assertFalse(o.events.stream().anyMatch(e->e.startsWith("personal:")));}
 @Test public void alreadyCanceledStopsWithoutNetworkCalls()throws Exception{Ops o=new Ops();o.canceled=true;try{o.run(120000);fail();}catch(InterruptedException expected){}assertEquals(List.of("stop"),o.events);}
 @Test public void failedRegistrationIsBounded()throws Exception{Ops o=new Ops();o.readySlot=0;o.readyRoute="188.114.99.1:500";o.registrationFails=true;try{o.run(120000);fail();}catch(IOException expected){}assertTrue(o.registered>=1&&o.registered<=2);assertFalse(o.committed);}

 @Test public void rotatesHostsAndSlotsBeforeSlowRetry()throws Exception{
  Ops o=new Ops();o.readySlot=1;o.readyRoute="188.114.99.1:500";o.run(120000);
  assertEquals(List.of("setup:0:188.114.99.1:500","stop","setup:1:188.114.98.1:500","stop","setup:2:188.114.97.1:500"),o.events.subList(0,5));
  assertEquals(4000,(int)o.budgets.get(0));assertEquals(8000,(int)o.budgets.get(8));
  assertTrue(o.committed);
 }
 @Test public void setupLogOnlyIncludesNumericDiagnostics(){
  ConnectionHistory h=new ConnectionHistory();h.setupMiss(2,500,4000,4001);h.setupMiss(0,1701,8000,300);
  assertTrue(h.text().contains("profile 3 · UDP 500 · Timed out"));assertTrue(h.text().contains("Not verified (300/8000 ms)"));
 }
}
