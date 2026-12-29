package com.kvpn.app;
import java.io.IOException;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
/** First-install only: rotate public setup identities, register once, verify personal routes before commit. */
final class WarpFirstSetupPolicy {
 static final long SETUP_MS=120000,AUTO_MS=40000;
 interface Operations {
  String setupProfile(int slot)throws Exception;
  boolean probe(String profile,String route,int budgetMs,boolean personal,int slot)throws Exception;
  String register(int budgetMs)throws Exception;
  default void missed(int slot,int port,int budget,long elapsed){}
  void stop();
  void commit(String personal,String route)throws Exception;
 }
 static final class Result {final String profile,route;final int setupSlot;Result(String p,String r,int s){profile=p;route=r;setupSlot=s;}}
 static List<Integer> slots(int selected){LinkedHashSet<Integer> ids=new LinkedHashSet<>();int first=selected>=0&&selected<4?selected:0;for(int i=0;i<4;i++)ids.add((first+i)%4);return new ArrayList<>(ids);}
 static List<String> routes(String saved,boolean automatic){
  if(!automatic)return ConfigTools.validEndpoint(saved)?List.of(saved):List.of();
  LinkedHashSet<String> out=new LinkedHashSet<>();out.add("188.114.99.1:500");
  out.add("188.114.98.1:500");out.add("188.114.97.1:500");
  out.add("188.114.98.1:1701");out.add("162.159.195.88:2408");out.add("188.114.98.205:4500");
  if(ConfigTools.validEndpoint(saved)&&!saved.startsWith("engage."))out.add(saved);
  out.addAll(WarpRoutePolicy.candidates(saved,true));return new ArrayList<>(out);
 }
 private static void check(BooleanSupplier canceled)throws InterruptedException{if(canceled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedException("Setup canceled");}
 static Result connect(String saved,int selected,boolean automatic,long budget,LongSupplier clock,BooleanSupplier canceled,Operations ops)throws Exception {
  long start=clock.getAsLong(),end=start+budget,discoveryEnd=Math.min(end,start+Math.min(80000,Math.max(10000,budget-20000)));
  List<String> routes=routes(saved,automatic);String personal=null,bootstrapRoute="";int winningSlot=-1,registrations=0;boolean committed=false;
  try{
   // Cover multiple networks before retrying a host with another identity.
   List<Integer> ids=slots(selected);
   int width=Math.min(8,routes.size()),attempts=0;
   discovery:for(int pass=0;pass<4;pass++)for(int i=0;i<(pass<2?width:routes.size());i++){
    String route=routes.get(i);
    int slot=ids.get((i+pass)%4);
    int maximum=pass==0?WarpRoutePolicy.FAST_PROBE_MS:WarpRoutePolicy.SLOW_PROBE_MS;
    check(canceled);int remaining=WarpRoutePolicy.remaining(discoveryEnd,clock.getAsLong(),maximum);if(remaining<2000)break discovery;
    String setup=ops.setupProfile(slot);boolean ready=false;long began=clock.getAsLong();attempts++;
    try{ready=ops.probe(setup,route,remaining,false,slot);}catch(IOException unavailable){}
    check(canceled);
    if(!ready)ops.missed(slot,Integer.parseInt(route.substring(route.lastIndexOf(':')+1)),remaining,clock.getAsLong()-began);
    if(ready){int registrationBudget=WarpRoutePolicy.remaining(end,clock.getAsLong(),27000);if(registrationBudget<3000)throw new IOException("First setup timed out before registration. Tap Connect to retry.");
     try{registrations++;personal=ops.register(registrationBudget);check(canceled);bootstrapRoute=route;winningSlot=slot;break discovery;}
     catch(IOException unavailable){if(registrations>=2)throw new IOException("Setup routes connected, but device registration failed. Tap Connect to retry or import a WARP profile.");}
    }
    ops.stop();
   }
   check(canceled);ops.stop();
   if(personal==null)throw new IOException(registrations>0?"First setup 2/3: device registration failed. Retry Connect.":"First setup 1/3: no verified WARP route after "+attempts+" attempts. Try another network or Auto mode.");
   LinkedHashSet<String> candidates=new LinkedHashSet<>();candidates.add(bootstrapRoute);candidates.addAll(routes);
   long fastEnd=Math.max(clock.getAsLong(),end-Math.min(12000,Math.max(0,(end-clock.getAsLong())/3)));
   for(int pass=0;pass<2;pass++)for(String route:candidates){
    check(canceled);long deadline=pass==0?fastEnd:end;int remaining=WarpRoutePolicy.remaining(deadline,clock.getAsLong(),pass==0?WarpRoutePolicy.FAST_PROBE_MS:WarpRoutePolicy.SLOW_PROBE_MS);if(remaining<1500)break;
    boolean ready=false;try{ready=ops.probe(personal,route,remaining,true,winningSlot);}catch(IOException unavailable){}
    check(canceled);
    if(ready&&clock.getAsLong()<end){ops.commit(personal,route);committed=true;return new Result(personal,route,winningSlot);}
    ops.stop();
   }
   throw new IOException("The device profile was created, but its WARP routes did not verify. Tap Connect to retry or try another network. Existing profiles were kept.");
  }finally{if(!committed)ops.stop();}
 }
}
